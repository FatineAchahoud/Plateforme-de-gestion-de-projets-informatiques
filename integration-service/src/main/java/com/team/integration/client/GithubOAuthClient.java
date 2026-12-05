package com.team.integration.client;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;
import com.team.integration.dto.TokenResponse;
import com.team.integration.dto.DeviceCodeResponse;

@Component
public class GithubOAuthClient {

    private final RestClient restClient;      /* Outil de Spring qui permet au code Java de faire une requête HTTP vers un autre serveur, comme curl */
    private final String clientId;  /* Dans application.yml */

    public GithubOAuthClient(@Value("${github.client-id}") String clientId) {
        this.clientId = clientId;
        this.restClient = RestClient.builder()
                .baseUrl("https://github.com")
                .defaultHeader("Accept", "application/json")
                .build();
    }

    public DeviceCodeResponse requestDeviceCode() {
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("client_id", clientId);

        return restClient.post()
                .uri("/login/device/code")
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .body(form)    /* Données envoyées */
                .retrieve()   /* Envoyer et attendre */
                .body(DeviceCodeResponse.class);   /* Lire la réponse */
    }

    public TokenResponse requestAccessToken(String deviceCode) {
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("client_id", clientId);
        form.add("device_code", deviceCode);
        form.add("grant_type", "urn:ietf:params:oauth:grant-type:device_code");

        return restClient.post()
                .uri("/login/oauth/access_token")
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .body(form)
                .retrieve()
                .body(TokenResponse.class);
    }

    public TokenResponse refreshAccessToken(String refreshToken) {
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("client_id", clientId);
        form.add("grant_type", "refresh_token");
        form.add("refresh_token", refreshToken);

        return restClient.post()
                .uri("/login/oauth/access_token")
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .body(form)
                .retrieve()
                .body(TokenResponse.class);
    }
}