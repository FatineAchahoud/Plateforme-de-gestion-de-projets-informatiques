package com.team.desktop.auth;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.sun.net.httpserver.HttpServer;
import com.team.desktop.github.ApiException;
import com.team.desktop.github.IntegrationApi;

class AuthApiTest {

    private HttpServer server;
    private AuthApi authApi;
    private String url;
    private String lastAuthorization;
    private String lastUserId;
    private String lastBody;

    @BeforeEach
    void startServer() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.start();
        url = "http://127.0.0.1:" + server.getAddress().getPort();
        authApi = new AuthApi(url);
    }

    @AfterEach
    void stopServer() {
        server.stop(0);
    }

    private void respond(String route, int status, String body) {
        String[] parts = route.split(" ");
        server.createContext(parts[1], exchange -> {
            lastAuthorization = exchange.getRequestHeaders().getFirst("Authorization");
            lastUserId = exchange.getRequestHeaders().getFirst("X-User-Id");
            lastBody = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(parts[0].equals(exchange.getRequestMethod()) ? status : 405, bytes.length);
            exchange.getResponseBody().write(bytes);
            exchange.close();
        });
    }

    @Test
    void loginReturnsSession() throws ApiException {
        respond("POST /api/auth/login", 200, """
                {"token":"jwt","user":{"id":1,"firstName":"Ali","lastName":"Test","email":"ali@example.com","role":"USER"}}
                """);

        Session session = authApi.login("ali@example.com", "password");

        assertNull(lastAuthorization);
        assertEquals("jwt", session.token());
        assertEquals("ali@example.com", session.user().email());
        assertTrue(lastBody.contains("\"password\":\"password\""));
    }

    @Test
    void registerReturnsSession() throws ApiException {
        respond("POST /api/auth/register", 201, """
                {"token":"jwt","user":{"id":2,"firstName":"Ali","lastName":"Test","email":"ali@example.com","role":"USER"}}
                """);

        Session session = authApi.register("Ali", "Test", "ali@example.com", "password");

        assertNull(lastAuthorization);
        assertEquals(2L, session.user().id());
        assertTrue(lastBody.contains("\"firstName\":\"Ali\""));
        assertTrue(lastBody.contains("\"lastName\":\"Test\""));
    }

    @Test
    void rejectsMissingToken() {
        respond("POST /api/auth/login", 200, "{\"user\":{\"id\":1}}");

        assertThrows(ApiException.class, () -> authApi.login("ali@example.com", "password"));
    }

    @Test
    void sendsTokenToProtectedRoutes() throws ApiException {
        Session.User user = new Session.User(1L, "Ali", "Test", "ali@example.com", "USER");
        IntegrationApi api = new GatewayApi(url, new Session("test-token", user));
        respond("GET /api/users/me", 200, "{\"id\":1}");

        assertEquals(1L, api.get("/api/users/me", Session.User.class).id());
        assertEquals("Bearer test-token", lastAuthorization);
        assertNull(lastUserId);
    }
}
