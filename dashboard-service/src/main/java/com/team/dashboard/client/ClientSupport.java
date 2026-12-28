package com.team.dashboard.client;

import java.time.Duration;

import org.springframework.http.HttpHeaders;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

import com.team.dashboard.security.CurrentUser;

/* Ce que les trois clients ont en commun : délais d'attente courts et transmission de l'identité */
final class ClientSupport {

    private ClientSupport() {
    }

    /* Un service arrêté ne doit pas bloquer le tableau de bord : 2 s pour se connecter, 5 s pour répondre */
    static RestClient restClient(String baseUrl) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(2));
        factory.setReadTimeout(Duration.ofSeconds(5));
        return RestClient.builder().baseUrl(baseUrl).requestFactory(factory).build();
    }

    /* On appelle les autres services AU NOM de l'utilisateur : son JWT s'il en a un, et toujours X-User-Id
       (task-service ne lit que cet en-tête) */
    static void identify(HttpHeaders headers, CurrentUser user) {
        if (user.authorization() != null) {
            headers.set(HttpHeaders.AUTHORIZATION, user.authorization());
        }
        headers.set("X-User-Id", String.valueOf(user.userId()));
    }
}
