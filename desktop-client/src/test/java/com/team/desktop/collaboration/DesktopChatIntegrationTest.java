package com.team.desktop.collaboration;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.team.desktop.auth.AuthApi;
import com.team.desktop.auth.Session;
import com.team.desktop.github.ApiException;
import com.team.desktop.ui.Assets;
import javafx.application.Platform;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.image.PixelFormat;
import javafx.scene.input.*;
import javafx.scene.layout.StackPane;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.net.URI;
import java.net.http.*;
import java.nio.file.Path;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.*;
import java.util.function.BooleanSupplier;

import static org.junit.jupiter.api.Assertions.*;
import static com.team.desktop.collaboration.ChatModels.*;

@EnabledIfEnvironmentVariable(named = "CHAT_ISOLATED_TEST", matches = "true")
class DesktopChatIntegrationTest {
    private static final ObjectMapper JSON = new ObjectMapper();
    private final ChatApi api = new ChatApi();
    private final AuthApi auth = new AuthApi(ChatApi.GATEWAY_URL);
    private final String secret = UUID.randomUUID().toString();

    @BeforeAll static void startFx() { Platform.startup(() -> Platform.setImplicitExit(false)); }
    @AfterAll static void stopFx() { Platform.exit(); }

    @Test void gatewayRejectsAnonymousChat() throws Exception {
        var request = HttpRequest.newBuilder(URI.create(ChatApi.GATEWAY_URL + "/api/collaboration/inbox")).build();
        var response = HttpClient.newHttpClient().send(request, HttpResponse.BodyHandlers.ofString());
        assertEquals(401, response.statusCode());
        assertTrue(response.body().contains("Authentication required"));
    }

    @Test void clientUsesRealLoginRolesParticipantsAndCursor() throws Exception {
        Login a = account("admin"), b = account("membre");
        assertEquals(401, assertThrows(ApiException.class, () -> auth.login(a.user().email(), "incorrect")).getStatus());
        var project = project(a, b);
        assertTrue(project.admin());
        var general = api.general(b, project);
        assertEquals(general.id(), api.general(a, project).id());
        var channel = api.channel(a, project, "revue", "Revue");
        assertEquals(409, assertThrows(ApiException.class, () -> api.channel(a, project, "revue", "Revue")).getStatus());
        assertEquals(403, assertThrows(ApiException.class, () -> api.history(b, channel.id(), null)).getStatus());
        api.add(a, channel.id(), b.user().id());
        assertEquals(2, api.participants(a, channel.id()).size());
        assertTrue(api.projectMembers(a, project).stream().anyMatch(m -> b.user().email().equals(m.userEmail())));
        api.remove(a, channel.id(), b.user().id());
        assertEquals(403, assertThrows(ApiException.class, () -> api.send(b, channel.id(), "test")).getStatus());
        assertEquals(404, assertThrows(ApiException.class, () -> api.history(a, UUID.randomUUID(), null)).getStatus());
        var group = api.group(a, "Groupe de révision");
        api.add(a, group.id(), b.user().id());
        assertEquals(b.user().id(), api.transfer(a, group.id(), b.user().id()).groupManagerUserId());
        var direct = api.direct(a, b.user().id());
        assertEquals(direct.id(), api.direct(b, a.user().id()).id());
        assertTrue(direct.label(a.user().id()).contains(b.user().id()));
        assertEquals(2, api.personal(a).size());
        var oldest = api.send(a, direct.id(), "Premier");
        for (int n = 0; n < 30; n++) api.send(b, direct.id(), "Message " + n);
        var page = api.history(a, direct.id(), null);
        assertTrue(page.hasNext());
        assertEquals(oldest.id(), api.history(a, direct.id(), page).items().getFirst().id());
        assertEquals(30L,api.inbox(a).unreadMessages().get(direct.id()));
        var notices=api.notifications(a,0);
        assertTrue(notices.hasNext());
        var more=api.notifications(a,1);
        assertFalse(more.items().isEmpty());
        assertTrue(java.util.Collections.disjoint(notices.items(),more.items()));
        assertEquals(30L,api.inbox(a).unreadMessages().get(direct.id()));
    }

    @Test void sharedSessionSendAndRender() throws Exception {
        Session session = register("designer");
        Login a = new Login(session), b = account("collegue");
        var project = project(a, b);
        var room = api.channel(a, project, "conception", "Conception");
        api.general(a, project);
        api.channel(a, project, "livraison", "Livraison");
        api.add(a, room.id(), b.user().id());
        api.send(b, room.id(), "La maquette de navigation est prête. On la relit ensemble ?");
        api.send(a, room.id(), "Oui, je vérifie les parcours du tableau de bord.");
        api.send(b, room.id(), "Je mets aussi à jour la liste des écrans pour la soutenance.");
        Scene scene = fx(() -> {
            var page = new CollaborationPage(session, () -> fail("Session expirée"));
            var root = new StackPane(page);
            root.getStyleClass().add("workspace");
            if (Assets.loadFonts()) root.getStyleClass().add("classic-fonts");
            var view = new Scene(root, 980, 690);
            view.getStylesheets().add(getClass().getResource("/com/team/desktop/tesserae.css").toExternalForm());
            root.applyCss(); root.layout();
            assertNull(view.lookup("#loginButton"));
            assertNull(view.lookup("#password"));
            assertEquals(session.user().email(), ((Label)view.lookup("#account")).getText());
            return view;
        });
        await(() -> {
            scene.getRoot().applyCss();
            scene.getRoot().layout();
            return scene.getRoot().lookupAll(".chat-text").size() == 3;
        });
        fx(() -> {
            var area = (TextArea)scene.lookup(".chat-composer");
            area.setText("Parfait, rendez-vous dans ce canal après la revue.");
            area.fireEvent(new KeyEvent(KeyEvent.KEY_PRESSED, "", "", KeyCode.ENTER, false,false,false,false));
            return null;
        });
        await(() -> scene.getRoot().lookupAll(".chat-text").size() == 4);
        assertEquals(4, api.history(b, room.id(), null).items().size());
        await(() -> ((Label)scene.lookup("#liveStatus")).getText().equals("En direct"));
        api.send(b,room.id(),"Message instantané");
        await(() -> scene.getRoot().lookupAll(".chat-text").size() == 5);
        // Close the actual transport; the production listener must reconnect and issue REST catch-up.
        var connection = fx(() -> {
            var page = (CollaborationPage)scene.lookup("#workspace").getParent().getParent();
            var liveField = CollaborationPage.class.getDeclaredField("live");
            liveField.setAccessible(true);
            var socketField = LiveChat.class.getDeclaredField("socket");
            socketField.setAccessible(true);
            return (WebSocket) socketField.get(liveField.get(page));
        });
        connection.sendClose(WebSocket.NORMAL_CLOSURE,"test").join();
        await(() -> ((Label)scene.lookup("#liveStatus")).getText().startsWith("Hors ligne"));
        api.send(b,room.id(),"Envoyé pendant la coupure");
        await(() -> ((Label)scene.lookup("#liveStatus")).getText().equals("En direct")
                && scene.getRoot().lookupAll(".chat-text").size() == 6);
        var latest = api.history(a, room.id(), null).items().getFirst();
        fx(() -> {
            var pane = (MessagePane)scene.lookup(".chat-composer").getParent().getParent();
            pane.receive(List.of(latest), false, false);
            assertEquals(6, scene.getRoot().lookupAll(".chat-text").size());
            scene.getRoot().applyCss();
            scene.getRoot().layout();
            var image = scene.snapshot(null);
            int width = (int)image.getWidth(), height = (int)image.getHeight();
            int[] pixels = new int[width * height];
            image.getPixelReader().getPixels(0, 0, width, height, PixelFormat.getIntArgbInstance(), pixels, 0, width);
            var png = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
            png.setRGB(0, 0, width, height, pixels, 0, width);
            ImageIO.write(png, "png", Path.of("target", "collaboration-chat.png").toFile());
            ((TextField)scene.lookup("#search")).setText("conc");
            assertEquals(1, ((ListView<?>)scene.lookup("#rooms")).getItems().size());
            ((TextField)scene.lookup("#search")).clear();
            var page = (CollaborationPage)scene.lookup(".chat-page");
            page.logout();
            assertTrue(((ListView<?>)scene.lookup("#rooms")).getItems().isEmpty());
            assertTrue(((Label)scene.lookup("#account")).getText().isEmpty());
            return null;
        });
    }
    private static final class Probe implements WebSocket.Listener, AutoCloseable {
        private final BlockingQueue<com.fasterxml.jackson.databind.JsonNode> events = new LinkedBlockingQueue<>();
        private final StringBuilder buffer = new StringBuilder();
        private final WebSocket socket;
        Probe(Login login, UUID id) {
            var uri = URI.create(ChatApi.GATEWAY_URL.replaceFirst("^http", "ws") + "/ws/collaboration");
            socket = HttpClient.newHttpClient().newWebSocketBuilder().header("Authorization","Bearer " + login.token())
                    .buildAsync(uri,this).orTimeout(6,TimeUnit.SECONDS).join();
            socket.sendText(id.toString(),true).join();
        }
        public CompletionStage<?> onText(WebSocket ws, CharSequence data, boolean last) {
            buffer.append(data);
            if (last) {
                try { events.add(JSON.readTree(buffer.toString())); }
                catch (Exception e) { throw new AssertionError(e); }
                buffer.setLength(0);
            }
            ws.request(1); return null;
        }
        com.fasterxml.jackson.databind.JsonNode next(String type) throws Exception {
            var event = events.poll(8,TimeUnit.SECONDS);
            while(event!=null && !"inbox".equals(type) && "inbox".equals(event.path("type").asText()))
                event=events.poll(8,TimeUnit.SECONDS);
            assertNotNull(event);
            assertEquals(type,event.path("type").asText());
            return event;
        }
        public void close() { socket.abort(); }
    }

    @Test void subscriptionsFollowCommitsAndCurrentMembership() throws Exception {
        Login admin = account("responsable"), reader = account("lecteur"), outsider = account("externe");
        var project = project(admin,reader);
        var room = api.channel(admin, project,"temps-reel","Temps réel");
        var rejected = assertThrows(CompletionException.class,
                () -> new Probe(new Login("invalid", outsider.user()),room.id()));
        assertEquals(401,((WebSocketHandshakeException)rejected.getCause()).getResponse().statusCode());
        api.add(admin,room.id(),reader.user().id());
        try (var a = new Probe(admin,room.id()); var b = new Probe(reader,room.id()); var other = new Probe(outsider,room.id())) {
            a.next("subscribed"); b.next("subscribed"); other.next("denied");
            assertThrows(ApiException.class, () -> api.send(admin,room.id(),"isolated-rollback-probe"));
            var first = api.send(admin,room.id(),"Publié");
            assertEquals(first.id().toString(), b.next("message").at("/message/id").asText());
            assertEquals(first.id().toString(), a.next("message").at("/message/id").asText());
            assertEquals(List.of(first.id()), api.history(reader,room.id(),null).items().stream().map(Message::id).toList());
            var reply = api.send(reader,room.id(),"Reçu");
            assertEquals(reply.id().toString(), a.next("message").at("/message/id").asText());
            b.next("message");
            api.remove(admin,room.id(),reader.user().id());
            api.send(admin,room.id(),"Après retrait local");
            b.next("denied");
            assertNull(other.events.poll(300,TimeUnit.MILLISECONDS));
        }
        var group = api.group(admin,"Groupe direct");
        api.add(admin, group.id(), reader.user().id());
        try (var b = new Probe(reader,group.id())) {
            b.next("subscribed");
            api.remove(admin,group.id(),reader.user().id());
            api.send(admin,group.id(),"Après retrait du groupe");
            b.next("denied");
        }
        var general = api.general(reader,project);
        try (var b = new Probe(reader,general.id())) {
            b.next("subscribed");
            var request = HttpRequest.newBuilder(URI.create(ChatApi.GATEWAY_URL + "/api/projects/"
                    + project.id() + "/members/" + reader.user().id())).header("Authorization","Bearer " + admin.token()).DELETE().build();
            assertEquals(204,HttpClient.newHttpClient().send(request,HttpResponse.BodyHandlers.discarding()).statusCode());
            api.send(admin,general.id(),"Après retrait du projet");
            assertFalse(api.inbox(reader).unreadMessages().containsKey(room.id()));
            assertTrue(api.notifications(reader,0).items().stream().noneMatch(n->n.conversationId().equals(room.id())));
            b.next("denied");
        }
    }

    @Test void inboxReadPositionsAndPresenceSurviveReconnect() throws Exception {
        Login a=account("source"),b=account("dest"),outsider=account("tiers");
        var other=api.group(b,"Autre conversation");
        var room=api.group(a,"Groupe de travail");
        api.add(a,room.id(),b.user().id());
        assertEquals(1,api.inbox(b).unreadNotifications());
        assertEquals(0,api.inbox(a).unreadNotifications());
        try(var first=new Probe(b,other.id())) {
            first.next("subscribed");
            try(var second=new Probe(b,other.id())) {
                second.next("subscribed");
                assertTrue(online(a,room.id(),b));
            }
            assertTrue(online(a,room.id(),b));
            assertThrows(ApiException.class,()->api.send(a,room.id(),"isolated-rollback-probe"));
            var m1=api.send(a,room.id(),"Un");
            first.next("inbox");
            var m2=api.send(a,room.id(),"Deux");
            api.send(b,room.id(),"Ma réponse");
            assertEquals(2L,api.inbox(b).unreadMessages().get(room.id()));
            assertEquals(3,api.inbox(b).unreadNotifications());
            var notice=api.notifications(b,0).items().getFirst();
            assertEquals(404,assertThrows(ApiException.class,()->api.readNotice(outsider,notice.id())).getStatus());
            api.readNotice(b,notice.id());
            assertEquals(2,api.inbox(b).unreadNotifications());
            assertEquals(2L,api.inbox(b).unreadMessages().get(room.id()));
            var unrelated=api.send(b,other.id(),"Autre");
            assertEquals(400,assertThrows(ApiException.class,()->api.markRead(b,room.id(),unrelated.id())).getStatus());
            api.markRead(b,room.id(),m2.id());
            api.markRead(b,room.id(),m1.id());
            var reconnected = new Login(auth.login(b.user().email(), secret));
            assertEquals(0L,api.inbox(reconnected).unreadMessages().getOrDefault(room.id(),0L));
            assertEquals(2,api.inbox(reconnected).unreadNotifications());
            api.readNotice(b,null);
            assertEquals(0,api.inbox(b).unreadNotifications());
            api.send(a,room.id(),"Trois");
            assertEquals(1L,api.inbox(b).unreadMessages().get(room.id()));
            api.remove(a,room.id(),b.user().id());
            assertFalse(api.inbox(b).unreadMessages().containsKey(room.id()));
            assertTrue(api.notifications(b,0).items().isEmpty());
        }
        api.add(a,room.id(),b.user().id());
        for(int i=0;i<30 && online(a,room.id(),b);i++) Thread.sleep(50);
        assertFalse(online(a,room.id(),b));
    }
    private boolean online(Login actor,UUID room,Login target) throws ApiException {
        return api.participants(actor,room).stream().anyMatch(m->m.userId().equals(target.user().id()) && m.online());
    }

    private Login account(String prefix) throws Exception {
        return new Login(register(prefix));
    }
    private Session register(String prefix) throws ApiException {
        String email = prefix + "." + UUID.randomUUID().toString().substring(0, 8) + "@example.org";
        return auth.register(prefix, "Test", email, secret);
    }
    private Project project(Login admin, Login member) throws Exception {
        String url = ChatApi.GATEWAY_URL + "/api/projects";
        fixture(url, admin, Map.of("name", "Atelier Tesserae"));
        var project = api.projects(admin).getFirst();
        fixture(url + "/" + project.id() + "/members", admin,
                Map.of("userId", Long.parseLong(member.user().id()), "projectRole", "USER", "userEmail", member.user().email()));
        return project;
    }
    private void fixture(String url, Login login, Object data) throws Exception {
        var request = HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(10))
                .header("Content-Type", "application/json");
        if (login != null) request.header("Authorization", "Bearer " + login.token());
        var response = HttpClient.newHttpClient().send(request.POST(HttpRequest.BodyPublishers.ofString(
                JSON.writeValueAsString(data))).build(), HttpResponse.BodyHandlers.discarding());
        assertEquals(201, response.statusCode());
    }
    private static <T> T fx(Callable<T> action) throws Exception {
        var task = new FutureTask<>(action);
        Platform.runLater(task);
        return task.get(10, TimeUnit.SECONDS);
    }
    private static void await(BooleanSupplier check) throws Exception {
        long deadline = System.nanoTime() + Duration.ofSeconds(20).toNanos();
        while (System.nanoTime() < deadline) {
            if (fx(check::getAsBoolean)) return;
            Thread.sleep(80);
        }
        fail("La vue JavaFX ne présente pas le résultat attendu.");
    }
}
