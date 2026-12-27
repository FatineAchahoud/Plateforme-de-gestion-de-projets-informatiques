package com.team.desktop.github;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.team.desktop.Session;

/*
 * Un client HTTP vers UN microservice : ajoute l'identité, envoie/lit le JSON, traduit les erreurs.
 * Une instance par service : integration-service (8088) et project-service (8082).
 */
public class IntegrationApi {

    private final HttpClient http = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5))
            .build();
    private final ObjectMapper json = new ObjectMapper()
            .configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);

    private final String baseUrl;
    private final Session session;
    private final String serviceLabel;

    public IntegrationApi(String baseUrl, Session session) {
        this(baseUrl, session, "integration-service (port 8088)");
    }

    public IntegrationApi(String baseUrl, Session session, String serviceLabel) {
        this.baseUrl = baseUrl;
        this.session = session;
        this.serviceLabel = serviceLabel;
    }

    public <T> T get(String path, Class<T> type) throws ApiException {
        return send(HttpRequest.newBuilder(URI.create(baseUrl + path)).GET(), type);
    }

    public <T> T post(String path, Object body, Class<T> type) throws ApiException {
        return send(withJsonBody(path, body, "POST"), type);
    }

    public <T> T put(String path, Object body, Class<T> type) throws ApiException {
        return send(withJsonBody(path, body, "PUT"), type);
    }

    public <T> T patch(String path, Object body, Class<T> type) throws ApiException {
        return send(withJsonBody(path, body, "PATCH"), type);
    }

    public void delete(String path) throws ApiException {
        send(HttpRequest.newBuilder(URI.create(baseUrl + path)).DELETE(), Void.class);
    }

    private HttpRequest.Builder withJsonBody(String path, Object body, String method) throws ApiException {
        String payload;
        try {
            payload = body == null ? "" : json.writeValueAsString(body);
        } catch (IOException e) {
            throw new ApiException(0, "Impossible de préparer la requête");
        }
        return HttpRequest.newBuilder(URI.create(baseUrl + path))
                .header("Content-Type", "application/json; charset=utf-8")
                .method(method, HttpRequest.BodyPublishers.ofString(payload, StandardCharsets.UTF_8));
    }

    private <T> T send(HttpRequest.Builder builder, Class<T> type) throws ApiException {
        builder.header("X-User-Id", session.getUserId())   /* TEMPORAIRE : deviendra "Authorization: Bearer <JWT>" */
                .header("Accept", "application/json")
                .timeout(Duration.ofSeconds(20));

        HttpResponse<String> response;
        try {
            response = http.send(builder.build(), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        } catch (IOException e) {
            throw new ApiException(0, serviceLabel + " est injoignable (est-il lancé ?)");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new ApiException(0, "Requête interrompue");
        }

        if (response.statusCode() >= 400) {
            throw new ApiException(response.statusCode(), errorMessage(response));
        }
        if (type == Void.class || response.body() == null || response.body().isBlank()) {
            return null;
        }
        try {
            return json.readValue(response.body(), type);
        } catch (IOException e) {
            throw new ApiException(response.statusCode(), "Réponse illisible du service");
        }
    }

    /* integration-service répond {"error": "..."} ; project-service répond {"message": "...", ...} */
    private String errorMessage(HttpResponse<String> response) {
        try {
            JsonNode node = json.readTree(response.body());
            if (node.hasNonNull("message")) {
                return node.get("message").asText();
            }
            if (node.hasNonNull("error")) {
                return node.get("error").asText();
            }
        } catch (IOException ignored) {
            // corps non JSON : message générique
        }
        return "Erreur HTTP " + response.statusCode();
    }
}
