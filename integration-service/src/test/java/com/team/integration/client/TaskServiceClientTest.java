package com.team.integration.client;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.sun.net.httpserver.HttpServer;
import com.team.integration.exception.IntegrationException;
import com.team.integration.security.CurrentUser;

/* Un faux task-service qui ne connaît que la tâche 12, dans le projet 2 */
class TaskServiceClientTest {

    private final CurrentUser user = new CurrentUser(1L, null);
    private HttpServer server;
    private TaskServiceClient client;

    @BeforeEach
    void start() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/api/tasks/", exchange -> {
            boolean known = exchange.getRequestURI().getPath().endsWith("/12");
            byte[] body = (known ? "{\"id\":12,\"title\":\"Login\",\"status\":\"TO_DO\",\"projectId\":2}" : "{}")
                    .getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "application/json");
            exchange.sendResponseHeaders(known ? 200 : 404, body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
        });
        server.start();
        client = new TaskServiceClient("http://127.0.0.1:" + server.getAddress().getPort());
    }

    @AfterEach
    void stop() {
        server.stop(0);
    }

    @Test
    void acceptsATaskOfTheProject() {
        assertThatCode(() -> client.requireTaskInProject(user, 2L, 12L)).doesNotThrowAnyException();
    }

    @Test
    void refusesATaskOfAnotherProjectOrUnknown() {
        assertThatThrownBy(() -> client.requireTaskInProject(user, 3L, 12L))
                .isInstanceOf(IntegrationException.class).hasMessageContaining("n'appartient pas");
        assertThatThrownBy(() -> client.requireTaskInProject(user, 2L, 99L))
                .isInstanceOf(IntegrationException.class).hasMessageContaining("n'existe pas");
    }

    @Test
    void acceptsTheTaskWhileTaskServiceIsNotRunning() {
        server.stop(0);
        assertThatCode(() -> client.requireTaskInProject(user, 2L, 99L)).doesNotThrowAnyException();
    }
}
