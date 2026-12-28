package com.team.dashboard.client;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;

import com.team.dashboard.security.CurrentUser;

class ClientSupportTest {

    /* Derrière la gateway, l'utilisateur a un JWT ; task-service exige quand même X-User-Id */
    @Test
    void userIdIsSentEvenWithAJwt() {
        HttpHeaders headers = new HttpHeaders();
        ClientSupport.identify(headers, new CurrentUser(7L, "Bearer jeton"));

        assertThat(headers.getFirst("X-User-Id")).isEqualTo("7");
        assertThat(headers.getFirst(HttpHeaders.AUTHORIZATION)).isEqualTo("Bearer jeton");
    }

    @Test
    void userIdIsSentAloneWithoutJwt() {
        HttpHeaders headers = new HttpHeaders();
        ClientSupport.identify(headers, new CurrentUser(7L, null));

        assertThat(headers.getFirst("X-User-Id")).isEqualTo("7");
        assertThat(headers.containsKey(HttpHeaders.AUTHORIZATION)).isFalse();
    }
}
