package com.team.integration.service;

import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.stereotype.Service;
import com.team.integration.dto.DeviceFlowPollResponse;
import com.team.integration.dto.TokenResponse;
import com.team.integration.client.GithubOAuthClient;
import com.team.integration.dto.DeviceCodeResponse;
import com.team.integration.dto.DeviceFlowStartResponse;
import com.team.integration.client.GithubApiClient;
import com.team.integration.repository.GithubAccountRepository;
import com.team.integration.security.TokenEncryptor;
import com.team.integration.dto.GithubUserResponse;
import com.team.integration.entity.GithubAccount;
import org.springframework.http.HttpStatus;
import com.team.integration.exception.IntegrationException;
import com.team.integration.dto.GithubStatusResponse;

@Service
public class GithubAuthService {

    private record PendingDeviceFlow(String deviceCode, Instant expiresAt) {
    }

    private final GithubOAuthClient githubOAuthClient;
    private final GithubApiClient githubApiClient;
    private final TokenEncryptor tokenEncryptor;
    private final GithubAccountRepository githubAccountRepository;
    private final Map<Long, PendingDeviceFlow> pendingFlows = new ConcurrentHashMap<>();
    private final Map<Long, Object> tokenLocks = new ConcurrentHashMap<>();   /* un verrou par utilisateur */

    public GithubAuthService(GithubOAuthClient githubOAuthClient,
                             GithubApiClient githubApiClient,
                             TokenEncryptor tokenEncryptor,
                             GithubAccountRepository githubAccountRepository) {
        this.githubOAuthClient = githubOAuthClient;
        this.githubApiClient = githubApiClient;
        this.tokenEncryptor = tokenEncryptor;
        this.githubAccountRepository = githubAccountRepository;
    }

    public DeviceFlowStartResponse startDeviceFlow(Long userId) {
        DeviceCodeResponse github = githubOAuthClient.requestDeviceCode();

        pendingFlows.put(userId, new PendingDeviceFlow(
                github.deviceCode(),
                Instant.now().plusSeconds(github.expiresIn())));

        return new DeviceFlowStartResponse(
                github.userCode(),
                github.verificationUri(),
                github.expiresIn(),
                github.interval());
    }

    public DeviceFlowPollResponse pollDeviceFlow(Long userId) {

        /* Vérifie auprès de GitHub si l'utilisateur a autorisé l'application.
       Elle est appelée régulièrement par JavaFX après le "start" et renvoie un statut
       (PENDING, SLOW_DOWN, AUTHORIZED, DENIED ou EXPIRED), jamais les jetons. */


        PendingDeviceFlow flow = pendingFlows.get(userId);

        if (flow == null || Instant.now().isAfter(flow.expiresAt())) {
            pendingFlows.remove(userId);
            return new DeviceFlowPollResponse("EXPIRED");
        }

        TokenResponse token = githubOAuthClient.requestAccessToken(flow.deviceCode());

        if (token.error() == null) {
            saveAccount(userId, token);    /* on enregistre le compte et les jetons chiffrés */
            pendingFlows.remove(userId);   /* le device_code ne sert plus, on le jette */
            return new DeviceFlowPollResponse("AUTHORIZED");
        }

        return switch (token.error()) {
            case "authorization_pending" -> new DeviceFlowPollResponse("PENDING");
            case "slow_down" -> new DeviceFlowPollResponse("SLOW_DOWN");
            case "access_denied" -> {
                pendingFlows.remove(userId);
                yield new DeviceFlowPollResponse("DENIED");
            }
            default -> {
                pendingFlows.remove(userId);
                yield new DeviceFlowPollResponse("EXPIRED");
            }
        };
    }


    private void saveAccount(Long userId, TokenResponse token) {
        /* On demande à GitHub qui s'est connecté, avec le jeton qu'on vient de recevoir */
        GithubUserResponse githubUser = githubApiClient.getAuthenticatedUser(token.accessToken());

        /* Si l'utilisateur s'est déjà connecté avant, on met à jour sa ligne au lieu d'en créer une 2e */
        GithubAccount account = githubAccountRepository.findByUserId(userId)
                .orElseGet(GithubAccount::new);

        account.setUserId(userId);
        account.setGithubUserId(githubUser.id());
        account.setGithubLogin(githubUser.login());

        /* Les jetons sont chiffrés avant d'être écrits en base */
        applyTokens(account, token);

        githubAccountRepository.save(account);
    }


    /* Range les jetons reçus dans le compte : chiffrés, avec leurs dates de fin */
    private void applyTokens(GithubAccount account, TokenResponse token) {
        account.setAccessTokenEncrypted(tokenEncryptor.encrypt(token.accessToken()));
        account.setRefreshTokenEncrypted(tokenEncryptor.encrypt(token.refreshToken()));

        /* GitHub donne des durées en secondes : on stocke des dates de fin */
        Instant now = Instant.now();
        account.setAccessTokenExpiresAt(now.plusSeconds(token.expiresIn()));
        account.setRefreshTokenExpiresAt(now.plusSeconds(token.refreshTokenExpiresIn()));
    }


    /* Renvoie un access_token utilisable pour cet utilisateur, en le renouvelant s'il a expiré */
    public String getValidAccessToken(Long userId) {
        /* Un refresh_token ne sert qu'une fois : si plusieurs requêtes arrivent ensemble, la première
           renouvelle, les autres attendent puis relisent en base le jeton tout neuf */
        synchronized (tokenLocks.computeIfAbsent(userId, id -> new Object())) {
            return readOrRefreshAccessToken(userId);
        }
    }

    private String readOrRefreshAccessToken(Long userId) {
        GithubAccount account = githubAccountRepository.findByUserId(userId)
                .orElseThrow(() -> new IntegrationException(HttpStatus.NOT_FOUND,
                        "Aucun compte GitHub connecté pour cet utilisateur"));

        /* Encore valable (avec 60 s de marge) : on le déchiffre et on le rend */
        if (Instant.now().plusSeconds(60).isBefore(account.getAccessTokenExpiresAt())) {
            return tokenEncryptor.decrypt(account.getAccessTokenEncrypted());
        }

        /* Le refresh_token a lui aussi expiré : l'utilisateur doit refaire le device flow */
        if (Instant.now().isAfter(account.getRefreshTokenExpiresAt())) {
            throw new IntegrationException(HttpStatus.UNAUTHORIZED,
                    "Connexion GitHub expirée, reconnexion nécessaire");
        }

        /* Sinon on renouvelle avec le refresh_token */
        TokenResponse refreshed = githubOAuthClient.refreshAccessToken(
                tokenEncryptor.decrypt(account.getRefreshTokenEncrypted()));

        if (refreshed.error() != null) {
            throw new IntegrationException(HttpStatus.UNAUTHORIZED,
                    "Renouvellement refusé par GitHub : " + refreshed.error());
        }

        /* On enregistre les NOUVEAUX jetons : l'ancien refresh_token est désormais mort */
        applyTokens(account, refreshed);
        githubAccountRepository.save(account);

        return refreshed.accessToken();
    }

    /* Dit sous quel compte GitHub l'utilisateur est connecté, en interrogeant GitHub avec son jeton */
    public GithubUserResponse getConnectedUser(Long userId) {
        String accessToken = getValidAccessToken(userId);
        return githubApiClient.getAuthenticatedUser(accessToken);
    }


    /* Statut de connexion GitHub, lu en base (aucun appel à GitHub) */
    public GithubStatusResponse getStatus(Long userId) {
        return githubAccountRepository.findByUserId(userId)
                .map(account -> new GithubStatusResponse(
                        account.getRefreshTokenExpiresAt() != null
                                && Instant.now().isBefore(account.getRefreshTokenExpiresAt()),
                        account.getGithubLogin(),
                        account.getRefreshTokenExpiresAt()))
                .orElse(new GithubStatusResponse(false, null, null));
    }

    /* Déconnexion : on supprime le compte et ses jetons chiffrés, et un éventuel flux en cours */
    public void disconnect(Long userId) {
        githubAccountRepository.findByUserId(userId).ifPresent(githubAccountRepository::delete);
        pendingFlows.remove(userId);
    }

}