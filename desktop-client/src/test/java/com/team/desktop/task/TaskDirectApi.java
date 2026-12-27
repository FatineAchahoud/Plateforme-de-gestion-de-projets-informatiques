package com.team.desktop.task;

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

/* Faux gateway pour les essais locaux : route /api/projects vers 8082, le reste vers 8083,
   et envoie X-User-Id à la place du JWT. */
public final class TaskDirectApi extends IntegrationApi {

    private final String taskUrl;
    private final String projectUrl;
    private final long userId;
    private final HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
    private final ObjectMapper mapper = new ObjectMapper()
            .configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);

    public TaskDirectApi(String taskUrl, String projectUrl, long userId) {
        super(taskUrl, null);
        this.taskUrl = taskUrl;
        this.projectUrl = projectUrl;
        this.userId = userId;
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

    private <T> T send(String method, String path, Object body, Class<T> type) throws ApiException {
        String base = path.startsWith("/api/projects") ? projectUrl : taskUrl;
        HttpRequest.Builder request = HttpRequest.newBuilder(URI.create(base + path))
                .timeout(Duration.ofSeconds(20))
                .header("Accept", "application/json")
                .header("X-User-Id", String.valueOf(userId));
        try {
            if (body == null) {
                request.method(method, HttpRequest.BodyPublishers.noBody());
            } else {
                request.header("Content-Type", "application/json");
                request.method(method, HttpRequest.BodyPublishers.ofString(mapper.writeValueAsString(body)));
            }
            HttpResponse<String> response = client.send(request.build(), HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() >= 400) {
                throw new ApiException(response.statusCode(), errorMessage(response));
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
        } catch (IOException ignored) {
        }
        return "Erreur HTTP " + response.statusCode();
    }
}