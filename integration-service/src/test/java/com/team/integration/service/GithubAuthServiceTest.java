package com.team.integration.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;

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

    private TokenResponse error(String code) {
        return new TokenResponse(null, null, null, null, null, code, null, null);
    }
}