package com.team.desktop.collaboration;

import com.fasterxml.jackson.databind.*;
import com.team.desktop.github.ApiException;
import static com.team.desktop.collaboration.ChatModels.*;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.*;

final class ChatApi {
    static final String GATEWAY_URL = System.getenv().getOrDefault("GATEWAY_URL", "http://localhost:8080")
            .replaceAll("/+$", "");
    private final ObjectMapper json = new ObjectMapper().disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES);
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3)).build();
    private final String projects = GATEWAY_URL + "/api/projects";
    private final String chat = GATEWAY_URL + "/api/collaboration";

    List<Project> projects(Login session) throws ApiException { return pages(session, projects, Project.class); }
    List<Member> projectMembers(Login session, Project project) throws ApiException {
        return list(call(session, "GET", projects + "/" + project.id() + "/members", null), Member.class);
    }
    List<Conversation> channels(Login session, Project project) throws ApiException {
        return pages(session, chat + "/projects/" + project.id() + "/channels", Conversation.class);
    }
    List<Conversation> personal(Login session) throws ApiException {
        return pages(session, chat + "/conversations", Conversation.class);
    }
    Conversation general(Login session, Project project) throws ApiException {
        return conversation(session, "PUT", "/projects/" + project.id() + "/general", null);
    }
    Conversation channel(Login session, Project project, String key, String title) throws ApiException {
        return conversation(session, "POST", "/channels", Map.of("projectId", project.id(), "channelKey", key, "title", title));
    }
    Conversation group(Login session, String title) throws ApiException {
        return conversation(session, "POST", "/groups", Map.of("title", title));
    }
    Conversation direct(Login session, String id) throws ApiException {
        return conversation(session, "PUT", "/direct", Map.of("otherUserId", id));
    }
    List<Member> participants(Login session, UUID id) throws ApiException {
        return pages(session, chat + path(id) + "/participants", Member.class);
    }
    void add(Login session, UUID id, String user) throws ApiException {
        call(session, "POST", chat + path(id) + "/participants", Map.of("userId", user));
    }
    void remove(Login session, UUID id, String user) throws ApiException {
        call(session, "DELETE", chat + path(id) + "/participants/" + encode(user), null);
    }
    Conversation transfer(Login session, UUID id, String user) throws ApiException {
        return conversation(session, "PUT", path(id) + "/manager/" + encode(user), null);
    }
    Message send(Login session, UUID id, String content) throws ApiException {
        return read(call(session, "POST", chat + path(id) + "/messages", Map.of("content", content)), Message.class);
    }
    History history(Login session, UUID id, History cursor) throws ApiException {
        String query = "?size=30";
        if (cursor != null && cursor.hasNext()) {
            query += "&beforeSentAt=" + encode(cursor.nextBeforeSentAt()) + "&beforeId=" + cursor.nextBeforeId();
        }
        return read(call(session, "GET", chat + path(id) + "/messages" + query, null), History.class);
    }
    Inbox inbox(Login s) throws ApiException { return read(call(s,"GET",chat+"/inbox",null),Inbox.class); }
    Notices notifications(Login s,int page) throws ApiException {
        return read(call(s,"GET",chat+"/notifications?page="+page+"&size=20",null),Notices.class);
    }
    Conversation room(Login s,UUID id) throws ApiException {return conversation(s,"GET",path(id),null);}
    void readNotice(Login s,UUID id) throws ApiException {
        call(s,"PUT",chat+"/notifications/"+(id==null?"":id+"/")+"read",null);
    }
    void markRead(Login s,UUID room,UUID message) throws ApiException {
        call(s,"PUT",chat+path(room)+"/read/"+message,null);
    }
    private static String path(UUID id) { return "/conversations/" + id; }
    private static String encode(String text) { return URLEncoder.encode(text, StandardCharsets.UTF_8); }
    private Conversation conversation(Login session, String verb, String path, Object body) throws ApiException {
        return read(call(session, verb, chat + path, body), Conversation.class);
    }
    private <T> List<T> pages(Login session, String url, Class<T> type) throws ApiException {
        var all = new ArrayList<T>();
        for (int page = 0; ; page++) {
            var data = call(session, "GET", url + "?size=100&page=" + page, null);
            all.addAll(list(data.path("items"), type));
            if (!data.path("hasNext").asBoolean()) return all;
        }
    }
    private <T> List<T> list(JsonNode array, Class<T> type) throws ApiException {
        if (!array.isArray()) throw new ApiException(0, "Liste inattendue dans la réponse du service.");
        var result = new ArrayList<T>();
        for (var item : array) result.add(read(item, type));
        return result;
    }
    private <T> T read(JsonNode node, Class<T> type) throws ApiException {
        try { return json.treeToValue(node, type); }
        catch (IOException ex) { throw new ApiException(0, "Réponse du service illisible."); }
    }
    private JsonNode call(Login session, String method, String url, Object data) throws ApiException {
        try {
            var builder = HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(12))
                    .header("Accept", "application/json");
            builder.header("Authorization", "Bearer " + session.token());
            if (data != null) builder.header("Content-Type", "application/json");
            var body = data == null ? HttpRequest.BodyPublishers.noBody()
                    : HttpRequest.BodyPublishers.ofString(json.writeValueAsString(data));
            var response = http.send(builder.method(method, body).build(), HttpResponse.BodyHandlers.ofString());
            int status = response.statusCode();
            if (status < 200 || status >= 300) {
                String detail = switch (status) {
                    case 401 -> "Session expirée. Reconnectez-vous.";
                    case 403 -> "Vous ne disposez plus des droits nécessaires.";
                    case 404 -> "Cette ressource est introuvable.";
                    case 409 -> "Conflit avec l’état actuel de la conversation.";
                    case 400 -> "Vérifiez les valeurs saisies.";
                    default -> "Le service est indisponible (HTTP " + status + ").";
                };
                if (status == 400 || status == 409) {
                    try { detail = json.readTree(response.body()).path("detail").asText(detail); }
                    catch (IOException ignored) { /* Preserve the HTTP status for non-JSON errors. */ }
                }
                throw new ApiException(status, detail);
            }
            return response.body().isBlank() ? json.nullNode() : json.readTree(response.body());
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new ApiException(0, "Requête interrompue.");
        } catch (IOException ex) {
            throw new ApiException(0, "Connexion au service impossible. Vérifiez le réseau puis réessayez.");
        }
    }
}
