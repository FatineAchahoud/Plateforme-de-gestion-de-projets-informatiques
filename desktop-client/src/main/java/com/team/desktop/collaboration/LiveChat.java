package com.team.desktop.collaboration;

import com.fasterxml.jackson.databind.*;
import javafx.animation.PauseTransition;
import javafx.application.Platform;
import javafx.util.Duration;
import java.net.URI;
import java.net.http.*;
import java.util.UUID;
import java.util.concurrent.*;
import java.util.function.Consumer;
import static com.team.desktop.collaboration.ChatModels.*;

final class LiveChat {
    interface View {
        void status(String text);
        void inbox();
        void subscribed();
        void disconnected();
        void message(Message message);
        void denied(boolean expired);
    }
    private final View view;
    private final HttpClient http = HttpClient.newHttpClient();
    private final ObjectMapper json = new ObjectMapper().disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES);
    private final PauseTransition retry = new PauseTransition();
    private final URI url = URI.create(System.getenv().getOrDefault("COLLABORATION_SERVICE_URL","http://localhost:8087")
            .replaceFirst("^http","ws").replaceAll("/+$","") + "/ws/collaboration");
    private Login login;
    private UUID room;
    private WebSocket socket;
    private int version, attempts;

    LiveChat(View view) { this.view = view; }

    void select(Login next, UUID id) {
        if (login == next && java.util.Objects.equals(room,id)) return;
        close();
        login = next;
        room = id;
        if (login != null) connect();
    }
    void close() {
        version++;
        retry.stop();
        if (socket != null) socket.abort();
        socket = null;
        login = null;
        room = null;
        attempts = 0;
    }
    private void connect() {
        int request = ++version;
        view.status("Connexion au direct…");
        var listener = new WebSocket.Listener() {
            private final StringBuilder buffer = new StringBuilder();
            public void onOpen(WebSocket ws) {
                Platform.runLater(() -> {
                    if (request != version) { ws.abort(); return; }
                    socket = ws;
                    view.inbox();
                    if (room != null) ws.sendText(room.toString(), true).whenComplete((ok,e) -> {
                        if (e != null) lost(request,false);
                    });
                    else view.status("Connecté");
                    ws.request(1);
                });
            }
            public CompletionStage<?> onText(WebSocket ws, CharSequence data, boolean last) {
                buffer.append(data);
                if (last) {
                    String payload = buffer.toString();
                    buffer.setLength(0);
                    Platform.runLater(() -> { if (request == version) handle(payload,request); });
                }
                ws.request(1);
                return null;
            }
            public CompletionStage<?> onClose(WebSocket ws, int code, String reason) {
                lost(request,code == 4401); return null;
            }
            public void onError(WebSocket ws, Throwable cause) { lost(request,false); }
        };
        http.newWebSocketBuilder().connectTimeout(java.time.Duration.ofSeconds(5))
                .header("Authorization","Bearer " + login.token()).buildAsync(url,listener)
                .whenComplete((ws,e) -> {
                    if (e != null) {
                        Throwable cause = e instanceof CompletionException ? e.getCause() : e;
                        lost(request, cause instanceof WebSocketHandshakeException h && h.getResponse().statusCode() == 401);
                    }
                });
    }
    private void handle(String payload, int request) {
        try {
            var event = json.readTree(payload);
            switch (event.path("type").asText()) {
                case "inbox" -> view.inbox();
                case "message" -> view.message(json.treeToValue(event.get("message"), Message.class));
                case "subscribed" -> { attempts = 0; view.status("En direct"); view.subscribed(); }
                case "denied" -> { view.status("Accès retiré"); view.denied(false); }
                default -> lost(request,false);
            }
        } catch (java.io.IOException ex) { lost(request,false); }
    }
    private void lost(int request, boolean expired) {
        Platform.runLater(() -> {
            if (request != version) return;
            version++;
            if (socket != null) socket.abort();
            socket = null;
            if (expired) { view.denied(true); return; }
            view.disconnected();
            int seconds = 1 << Math.min(attempts++,5);
            view.status("Hors ligne · reconnexion dans " + seconds + " s");
            retry.setDuration(Duration.seconds(seconds));
            retry.setOnFinished(e -> connect());
            retry.playFromStart();
        });
    }
}
