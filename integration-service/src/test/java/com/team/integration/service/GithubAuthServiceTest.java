package com.team.integration.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import com.team.integration.client.GithubApiClient;
import com.team.integration.client.GithubOAuthClient;
import com.team.integration.dto.DeviceCodeResponse;
import com.team.integration.dto.DeviceFlowStartResponse;
import com.team.integration.dto.GithubUserResponse;
import com.team.integration.dto.TokenResponse;
import com.team.integration.entity.GithubAccount;
import com.team.integration.repository.GithubAccountRepository;
import com.team.integration.security.TokenEncryptor;

class GithubAuthServiceTest {

    private GithubOAuthClient oauthClient;
    private GithubApiClient apiClient;
    private TokenEncryptor tokenEncryptor;
    private GithubAccountRepository repository;
    private GithubAuthService service;

    @BeforeEach
    void setUp() {
        /* De faux objets : ni GitHub ni base de données pendant les tests */
        oauthClient = mock(GithubOAuthClient.class);
        apiClient = mock(GithubApiClient.class);
        tokenEncryptor = mock(TokenEncryptor.class);
        repository = mock(GithubAccountRepository.class);
        service = new GithubAuthService(oauthClient, apiClient, tokenEncryptor, repository);

        when(oauthClient.requestDeviceCode()).thenReturn(new DeviceCodeResponse(
                "device-secret", "ABCD-1234", "https://github.com/login/device", 900, 5));
    }

    @Test
    void startNeverExposesTheDeviceCode() {
        DeviceFlowStartResponse response = service.startDeviceFlow(1L);

        assertThat(response.userCode()).isEqualTo("ABCD-1234");
        assertThat(response.toString()).doesNotContain("device-secret");
    }

    @Test
    void pollWithoutStartIsExpiredAndDoesNotCallGithub() {
        assertThat(service.pollDeviceFlow(1L).status()).isEqualTo("EXPIRED");
        verify(oauthClient, never()).requestAccessToken(any());
    }

    @Test
    void pollBeforeAuthorizationIsPending() {
        service.startDeviceFlow(1L);
        when(oauthClient.requestAccessToken("device-secret")).thenReturn(error("authorization_pending"));

        assertThat(service.pollDeviceFlow(1L).status()).isEqualTo("PENDING");
    }

    @Test
    void pollAfterRefusalIsDeniedThenForgotten() {
        service.startDeviceFlow(1L);
        when(oauthClient.requestAccessToken("device-secret")).thenReturn(error("access_denied"));

        assertThat(service.pollDeviceFlow(1L).status()).isEqualTo("DENIED");
        assertThat(service.pollDeviceFlow(1L).status()).isEqualTo("EXPIRED");   /* le secret a été jeté */
    }

    @Test
    void pollAfterAuthorizationSavesEncryptedTokens() {
        service.startDeviceFlow(1L);
        when(oauthClient.requestAccessToken("device-secret")).thenReturn(new TokenResponse(
                "ghu_access", "ghr_refresh", 28800, 15724800, "bearer", null, null, null));
        when(apiClient.getAuthenticatedUser("ghu_access")).thenReturn(new GithubUserResponse(236341923L, "aliiiimc"));
        when(repository.findByUserId(1L)).thenReturn(Optional.empty());
        when(tokenEncryptor.encrypt(any())).thenAnswer(call -> "chiffré:" + call.getArgument(0));

        assertThat(service.pollDeviceFlow(1L).status()).isEqualTo("AUTHORIZED");

        ArgumentCaptor<GithubAccount> saved = ArgumentCaptor.forClass(GithubAccount.class);
        verify(repository).save(saved.capture());
        assertThat(saved.getValue().getGithubLogin()).isEqualTo("aliiiimc");
        assertThat(saved.getValue().getAccessTokenEncrypted()).isEqualTo("chiffré:ghu_access");
        assertThat(saved.getValue().getRefreshTokenEncrypted()).isEqualTo("chiffré:ghr_refresh");
    }

    /* L'écran charge issues, commits et branches en même temps : un seul renouvellement doit partir chez GitHub */
    @Test
    void simultaneousRequestsRefreshTheTokenOnlyOnce() throws Exception {
        AtomicReference<GithubAccount> database = new AtomicReference<>(
                account("old_access", "old_refresh", Instant.now().minusSeconds(10)));
        when(repository.findByUserId(1L)).thenAnswer(call -> Optional.of(copy(database.get())));
        when(repository.save(any())).thenAnswer(call -> {
            database.set(copy(call.getArgument(0)));
            return call.getArgument(0);
        });
        when(tokenEncryptor.encrypt(any())).thenAnswer(call -> call.getArgument(0));
        when(tokenEncryptor.decrypt(any())).thenAnswer(call -> call.getArgument(0));
        when(oauthClient.refreshAccessToken(any())).thenAnswer(call -> {
            Thread.sleep(200);   /* GitHub met un peu de temps à répondre */
            return new TokenResponse("new_access", "new_refresh", 28800, 15724800, "bearer", null, null, null);
        });

        ExecutorService threads = Executors.newFixedThreadPool(3);
        try {
            CountDownLatch start = new CountDownLatch(1);
            List<Future<String>> results = new ArrayList<>();
            for (int i = 0; i < 3; i++) {
                results.add(threads.submit(() -> {
                    start.await();
                    return service.getValidAccessToken(1L);
                }));
            }
            start.countDown();
            for (Future<String> result : results) {
                assertThat(result.get(10, TimeUnit.SECONDS)).isEqualTo("new_access");
            }
        } finally {
            threads.shutdownNow();
        }
        verify(oauthClient, times(1)).refreshAccessToken("old_refresh");
    }

    private GithubAccount account(String access, String refresh, Instant accessExpiresAt) {
        GithubAccount account = new GithubAccount();
        account.setUserId(1L);
        account.setAccessTokenEncrypted(access);
        account.setRefreshTokenEncrypted(refresh);
        account.setAccessTokenExpiresAt(accessExpiresAt);
        account.setRefreshTokenExpiresAt(Instant.now().plusSeconds(3600));
        return account;
    }

    /* Comme une vraie base : chaque lecture donne un objet différent */
    private GithubAccount copy(GithubAccount source) {
        return account(source.getAccessTokenEncrypted(), source.getRefreshTokenEncrypted(),
                source.getAccessTokenExpiresAt());
    }

    private TokenResponse error(String code) {
        return new TokenResponse(null, null, null, null, null, code, null, null);
    }
}