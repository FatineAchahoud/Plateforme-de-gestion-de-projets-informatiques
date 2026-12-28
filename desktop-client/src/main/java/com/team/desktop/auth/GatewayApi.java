package com.team.desktop.auth;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.team.desktop.github.ApiException;
import com.team.desktop.github.IntegrationApi;

public final class GatewayApi extends IntegrationApi {

    private final String gatewayUrl;
    private final Session session;
    private final Runnable onSessionExpired;
    private final HttpClient client = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5))
            .build();
    private final ObjectMapper mapper = new ObjectMapper()
            .configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);

    public GatewayApi(String gatewayUrl, Session session) {
        this(gatewayUrl, session, null);
    }

    public GatewayApi(String gatewayUrl, Session session, Runnable onSessionExpired) {
        super(gatewayUrl, null);
        this.onSessionExpired = onSessionExpired;
        this.gatewayUrl = gatewayUrl;
        this.session = session;
    }

    @Override
    public <T> T get(String path, Class<T> type) throws ApiException {
        return send("GET", path, null, type);
    }

    @Override
    public <T> T post(String path, Object body, Class<T> type) throws ApiException {
        return send("POST", path, body, type);
    }

    @Override
    public <T> T put(String path, Object body, Class<T> type) throws ApiException {
        return send("PUT", path, body, type);
    }

    @Override
    public <T> T patch(String path, Object body, Class<T> type) throws ApiException {
        return send("PATCH", path, body, type);
    }

    @Override
    public void delete(String path) throws ApiException {
        send("DELETE", path, null, Void.class);
    }

    public void close() {
        client.shutdownNow();
    }

    private <T> T send(String method, String path, Object body, Class<T> type) throws ApiException {
        HttpRequest.Builder request = HttpRequest.newBuilder(URI.create(gatewayUrl + path))
                .timeout(Duration.ofSeconds(20))
                .header("Accept", "application/json");

        if (session != null) {
            request.header("Authorization", "Bearer " + session.token());
        }

        try {
            if (body == null) {
                request.method(method, HttpRequest.BodyPublishers.noBody());
            } else {
                request.header("Content-Type", "application/json");
                request.method(method, HttpRequest.BodyPublishers.ofString(mapper.writeValueAsString(body)));
            }

            HttpResponse<String> response = client.send(request.build(), HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() >= 400) {
                String message = errorMessage(response);
                if (session != null && response.statusCode() == 401 && "Invalid or expired token".equals(message)
                        && onSessionExpired != null) {
                    onSessionExpired.run();
                }
                throw new ApiException(response.statusCode(), message);
            }

            if (type == Void.class || response.body().isBlank()) {
                return null;
            }

            return mapper.readValue(response.body(), type);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new ApiException(0, "Requête interrompue");
        } catch (IOException e) {
            throw new ApiException(0, "Le serveur est injoignable ou sa réponse est invalide");
        }
    }

    private String errorMessage(HttpResponse<String> response) {
        try {
            JsonNode json = mapper.readTree(response.body());
            if (json != null && json.hasNonNull("message")) {
                return json.get("message").asText();
            }
            if (json != null && json.hasNonNull("error")) {
                return json.get("error").asText();
            }
        } catch (IOException ignored) {
        }
        return "Erreur HTTP " + response.statusCode();
    }
}
