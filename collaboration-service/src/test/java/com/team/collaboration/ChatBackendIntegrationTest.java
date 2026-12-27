package com.team.collaboration;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import static org.assertj.core.api.Assertions.assertThat;

/** Launched by scripts/test-backend.ps1 with three disposable services and databases. */
@EnabledIfEnvironmentVariable(named = "CHAT_ISOLATED_TEST", matches = "true")
class ChatBackendIntegrationTest {
    private static final ObjectMapper JSON = new ObjectMapper();
    private final HttpClient http = HttpClient.newHttpClient();
    private final String chat = System.getenv("CHAT_TEST_URL") + "/api/collaboration";
    private final String auth = System.getenv("CHAT_TEST_AUTH");
    private final String projects = System.getenv("CHAT_TEST_PROJECT") + "/api/projects";

    private record User(String id, String token) {
        @Override public String toString() { return id; }
    }

    @Test
    void authIsRequiredAndCannotBeReplacedByAClientHeader() throws Exception {
        var request = HttpRequest.newBuilder(URI.create(chat + "/conversations")).header("X-User-Id", "1").build();
        assertThat(http.send(request, HttpResponse.BodyHandlers.discarding()).statusCode()).isEqualTo(401);
        call("GET", chat + "/conversations", new User("1", "invalid"), null, 401);
        call("GET", chat + "/health", null, null, 200);
    }

    @Test
    void concurrentDirectOpenReturnsOneFixedPairAndMessagesUseServerIdentity() throws Exception {
        User a = register(), b = register(), outsider = register();
        var first = CompletableFuture.supplyAsync(() -> openDirect(a, b));
        var second = CompletableFuture.supplyAsync(() -> openDirect(b, a));
        String id = first.join();
        assertThat(second.join()).isEqualTo(id);
        String base = chat + "/conversations/" + id;
        assertThat(call("GET", base + "/participants", a, null, 200).get("items").size()).isEqualTo(2);
        call("POST", base + "/participants", a, Map.of("userId", outsider.id()), 403);
        call("DELETE", base + "/participants/" + b.id(), a, null, 403);
        call("PUT", chat + "/direct", a, Map.of("otherUserId", a.id()), 400);
        call("GET", base + "/messages", outsider, null, 403);
        call("POST", base + "/messages", outsider, Map.of("content", "hello"), 403);
        call("POST", base + "/messages", a, Map.of("content", " "), 400);
        call("POST", base + "/messages", a, Map.of("content", "a\0b"), 400);
        var oldest = call("POST", base + "/messages", a, Map.of("content", "premier", "senderUserId", outsider.id()), 201);
        assertThat(oldest.get("senderUserId").asText()).isEqualTo(a.id());
        var newest = call("POST", base + "/messages", b, Map.of("content", "second"), 201);
        var page = call("GET", base + "/messages?size=1", a, null, 200);
        assertThat(page.at("/items/0/id")).isEqualTo(newest.get("id"));
        assertThat(page.get("hasNext").asBoolean()).isTrue();
        call("POST", base + "/messages", b, Map.of("content", "arrivé après"), 201);
        var last = call("GET", base + "/messages?size=1&beforeSentAt=" + page.get("nextBeforeSentAt").asText()
                + "&beforeId=" + page.get("nextBeforeId").asText(), a, null, 200);
        assertThat(last.at("/items/0/id")).isEqualTo(oldest.get("id"));
        assertThat(last.get("hasNext").asBoolean()).isFalse();
        call("GET", base + "/messages?beforeId=" + oldest.get("id").asText(), a, null, 400);
        call("GET", base + "/messages?size=101", a, null, 400);
    }

    @Test
    void groupManagerCanTransferAndMembershipControlsHistory() throws Exception {
        User creator = register(), member = register();
        var group = call("POST", chat + "/groups", creator, Map.of("title", "Révision"), 201);
        String base = chat + "/conversations/" + group.get("id").asText();
        call("POST", base + "/messages", creator, Map.of("content", "avant invitation"), 201);
        call("GET", base + "/messages", member, null, 403);
        var first = call("POST", base + "/participants", creator, Map.of("userId", member.id()), 200);
        assertThat(call("GET", base + "/messages", member, null, 200).get("items").size()).isOne();
        call("DELETE", base + "/participants/" + creator.id(), creator, null, 409);
        call("DELETE", base + "/participants/" + member.id(), creator, null, 204);
        assertThat(call("GET", chat + "/conversations", member, null, 200).get("items").size()).isZero();
        call("GET", base + "/messages", member, null, 403);
        var again = call("POST", base + "/participants", creator, Map.of("userId", member.id()), 200);
        assertThat(again.get("id")).isEqualTo(first.get("id"));
        var changed = call("PUT", base + "/manager/" + member.id(), creator, null, 200);
        assertThat(changed.get("groupManagerUserId").asText()).isEqualTo(member.id());
        call("DELETE", base + "/participants/" + member.id(), creator, null, 403);
        call("DELETE", base + "/participants/" + creator.id(), member, null, 204);
        call("GET", base + "/messages", creator, null, 403);
    }

    @Test
    void actualProjectMembershipGovernsGeneralAndRestrictedChannels() throws Exception {
        User admin = register(), member = register(), outsider = register();
        var project = call("POST", projects, admin, Map.of("name", "Projet Collaboration"), 201);
        String id = project.get("id").asText();
        String membership = projects + "/" + id + "/members";
        call("POST", membership, admin, Map.of("userId", Long.parseLong(member.id()), "projectRole", "USER"), 201);
        String projectBase = chat + "/projects/" + id;
        call("PUT", projectBase + "/general", outsider, null, 403);
        var general = call("PUT", projectBase + "/general", member, null, 200);
        assertThat(call("PUT", projectBase + "/general", admin, null, 200).get("id")).isEqualTo(general.get("id"));
        String shared = chat + "/conversations/" + general.get("id").asText();
        call("POST", shared + "/messages", member, Map.of("content", "salut"), 201);
        assertThat(call("GET", shared + "/participants", member, null, 200).get("items").size()).isEqualTo(2);
        var channel = Map.of("projectId", id, "channelKey", "backend", "title", "Backend");
        call("POST", chat + "/channels", member, channel, 403);
        var restricted = call("POST", chat + "/channels", admin, channel, 201);
        call("POST", chat + "/channels", admin, channel, 409);
        String base = chat + "/conversations/" + restricted.get("id").asText();
        assertThat(call("GET", projectBase + "/channels", member, null, 200).get("items").size()).isOne();
        call("GET", base + "/messages", member, null, 403);
        call("POST", base + "/participants", admin, Map.of("userId", outsider.id()), 400);
        call("POST", base + "/participants", admin, Map.of("userId", member.id()), 200);
        call("POST", base + "/messages", member, Map.of("content", "message"), 201);
        assertThat(call("GET", projectBase + "/channels", member, null, 200).get("items").size()).isEqualTo(2);
        call("DELETE", membership + "/" + member.id(), admin, null, 204);
        call("GET", shared + "/messages", member, null, 403);
        call("GET", base + "/messages", member, null, 403);
        call("POST", base + "/messages", member, Map.of("content", "interdit"), 403);
        assertThat(call("GET", base + "/participants", admin, null, 200).get("items").size()).isOne();
    }

    private User register() throws Exception {
        String email = UUID.randomUUID() + "@example.org";
        String password = UUID.randomUUID().toString();
        call("POST", auth + "/api/auth/register", null,
                Map.of("email", email, "password", password, "firstName", "Chat", "lastName", "Test"), 201);
        var session = call("POST", auth + "/api/auth/login", null, Map.of("email", email, "password", password), 200);
        return new User(session.at("/user/id").asText(), session.get("token").asText());
    }

    private String openDirect(User actor, User other) {
        try {
            return call("PUT", chat + "/direct", actor, Map.of("otherUserId", other.id()), 200).get("id").asText();
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private JsonNode call(String method, String url, User user, Object body, int status) throws IOException, InterruptedException {
        var builder = HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(15));
        if (user != null) builder.header("Authorization", "Bearer " + user.token());
        if (body != null) builder.header("Content-Type", "application/json");
        var request = builder.method(method, body == null ? HttpRequest.BodyPublishers.noBody()
                : HttpRequest.BodyPublishers.ofString(JSON.writeValueAsString(body))).build();
        var result = http.send(request, HttpResponse.BodyHandlers.ofString());
        assertThat(result.statusCode()).as("%s %s", method, url).isEqualTo(status);
        return result.body().isBlank() ? JSON.nullNode() : JSON.readTree(result.body());
    }
}
