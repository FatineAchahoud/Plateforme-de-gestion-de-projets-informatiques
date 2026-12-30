package com.team.integration.client;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import com.sun.net.httpserver.HttpServer;
import com.team.integration.exception.IntegrationException;

/* Un faux project-service : l'utilisateur 1 est membre du projet 2, les autres non */
class ProjectServiceClientTest {

    private HttpServer server;
    private ProjectServiceClient client;

    @BeforeEach
    void start() throws Exception {
        server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.createContext("/", exchange -> {
            boolean member = exchange.getRequestURI().getPath().equals("/api/internal/projects/2/members/1/access");
            byte[] body = ("{\"projectId\":2,\"projectExists\":true,\"member\":" + member + "}")
                    .getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
        });
        server.start();
        client = new ProjectServiceClient("http://localhost:" + server.getAddress().getPort());
    }

    @AfterEach
    void stop() {
        server.stop(0);
    }

    @Test
    void tellsWhoIsAMember() {
        assertThat(client.isMember(2L, 1L)).isTrue();
        assertThat(client.isMember(2L, 9L)).isFalse();
    }

    @Test
    void refusesWhenProjectServiceIsNotRunning() {
        server.stop(0);

        assertThatThrownBy(() -> client.isMember(2L, 1L))
                .isInstanceOf(IntegrationException.class)
                .extracting("status").isEqualTo(HttpStatus.BAD_GATEWAY);
    }
}
