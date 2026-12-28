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
            String path = exchange.getRequestURI().getPath();
            boolean known = path.endsWith("/12");
            int status = known ? 200 : path.endsWith("/13") ? 403 : path.endsWith("/14") ? 500 : 404;
            byte[] body = (known ? "{\"id\":12,\"title\":\"Login\",\"status\":\"TO_DO\",\"projectId\":2}" : "{}")
                    .getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "application/json");
            exchange.sendResponseHeaders(status, body.length);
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
    void refusesATaskTheUserMayNotSee() {
        assertThatThrownBy(() -> client.requireTaskInProject(user, 2L, 13L))
                .isInstanceOf(IntegrationException.class).hasMessageContaining("pas accès");
    }

    @Test
    void refusesWhenTaskServiceFailsOrIsNotRunning() {
        assertThatThrownBy(() -> client.requireTaskInProject(user, 2L, 14L))
                .isInstanceOf(IntegrationException.class).hasMessageContaining("task-service");
        server.stop(0);
        assertThatThrownBy(() -> client.requireTaskInProject(user, 2L, 12L))
                .isInstanceOf(IntegrationException.class).hasMessageContaining("task-service");
    }
}
