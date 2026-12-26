package com.team.collaboration.realtime;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.team.collaboration.dto.MessageResponse;
import com.team.collaboration.security.ChatActor;
import com.team.collaboration.service.LiveAccess;
import jakarta.annotation.PreDestroy;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.socket.*;
import org.springframework.web.socket.handler.TextWebSocketHandler;
import java.io.IOException;
import java.util.*;
import java.util.concurrent.*;

@Component
public class LiveHub extends TextWebSocketHandler {
    private static final class Client {
        final WebSocketSession socket;
        final ChatActor actor;
        volatile UUID room;
        volatile long lastPong = System.nanoTime();
        final long expiresAt;
        Client(WebSocketSession socket,long expiresAt) {
            this.expiresAt=expiresAt;
            this.socket = socket;
            this.actor = (ChatActor)socket.getAttributes().get("actor");
        }
    }
    private final Map<String,Client> clients = new ConcurrentHashMap<>();
    private final ThreadPoolExecutor dispatch = new ThreadPoolExecutor(1, 1, 0, TimeUnit.SECONDS,
            new ArrayBlockingQueue<>(256), Thread.ofPlatform().daemon().name("chat-events").factory(),
            new ThreadPoolExecutor.CallerRunsPolicy());
    private final LiveAccess access;
    private final ObjectMapper json;
    public LiveHub(LiveAccess access, ObjectMapper json) { this.access = access; this.json = json; }

    @Override public void afterConnectionEstablished(WebSocketSession socket) throws IOException {
        socket.setTextMessageSizeLimit(512);
        // Auth has verified this exact Bearer token in the handshake. Its expiry also bounds presence.
        var actor=(ChatActor)socket.getAttributes().get("actor");
        try {
            var token=actor.authorization().substring(7).split("\\.");
            long exp=json.readTree(Base64.getUrlDecoder().decode(token[1])).path("exp").asLong(0);
            if(exp<=java.time.Instant.now().getEpochSecond()){socket.close(new CloseStatus(4401,"Session expirée"));return;}
            clients.put(socket.getId(),new Client(socket,exp));
        } catch(RuntimeException | com.fasterxml.jackson.core.JsonProcessingException e) {
            socket.close(new CloseStatus(4401,"Session invalide"));
        }
    }
    @Override protected void handleTextMessage(WebSocketSession socket, TextMessage msg) throws Exception {
        var client = clients.get(socket.getId());
        if (client == null) return;
        synchronized (client) {
            client.room = null;
            if ("-".equals(msg.getPayload())) return;
            UUID id;
            try { id = UUID.fromString(msg.getPayload()); }
            catch (IllegalArgumentException e) { close(client, CloseStatus.BAD_DATA); return; }
            try {
                access.whileAuthorized(client.actor, id, () -> {
                    client.room = id;
                    send(client, Map.of("type","subscribed","room",id));
                });
            } catch (ResponseStatusException ex) { denied(client, id, ex); }
        }
    }
    @TransactionalEventListener
    public void committed(MessageResponse message) {
        dispatch.execute(() -> {
            for (var client : clients.values()) {
                if (!message.conversationId().equals(client.room)) continue;
                synchronized (client) {
                    if (!message.conversationId().equals(client.room)) continue;
                    try {
                        access.whileAuthorized(client.actor, client.room,
                                () -> send(client, Map.of("type","message","message",message)));
                    } catch (ResponseStatusException ex) { denied(client, message.conversationId(), ex); }
                    catch (Exception ex) { close(client, CloseStatus.SERVER_ERROR); }
                }
            }
        });
    }
    private void denied(Client c, UUID room, ResponseStatusException ex) {
        c.room = null;
        if (ex.getStatusCode().value() == 401) { close(c, new CloseStatus(4401,"Session expirée")); return; }
        if (ex.getStatusCode().is5xxServerError()) { close(c, CloseStatus.SERVER_ERROR); return; }
        try { send(c, Map.of("type","denied","room",room)); }
        catch (IOException e) { close(c, CloseStatus.SERVER_ERROR); }
    }
    private void send(Client c, Object event) throws IOException {
        c.socket.sendMessage(new TextMessage(json.writeValueAsString(event)));
    }
    public boolean online(String user) {
        return clients.values().stream().anyMatch(c -> c.actor.userId().equals(user) && c.socket.isOpen()
                && c.expiresAt>java.time.Instant.now().getEpochSecond()
                && System.nanoTime()-c.lastPong < TimeUnit.SECONDS.toNanos(90));
    }
    @Override protected void handlePongMessage(WebSocketSession socket, PongMessage message) {
        var c=clients.get(socket.getId()); if (c!=null) c.lastPong=System.nanoTime();
    }

    @TransactionalEventListener
    public void inboxChanged(com.team.collaboration.service.InboxWriter.Change change) {
        var users=Set.copyOf(change.recipients());
        dispatch.execute(() -> {
            for (var c:clients.values()) {
                if (!users.contains(c.actor.userId())) continue;
                synchronized (c) {
                    try {
                        if (change.conversationId()!=null)
                            access.whileAuthorized(c.actor,change.conversationId(),()->send(c,Map.of("type","inbox")));
                        else { access.validate(c.actor); send(c,Map.of("type","inbox")); }
                    } catch (ResponseStatusException ex) {
                        if (ex.getStatusCode().value()==401) close(c,new CloseStatus(4401,"Session expirée"));
                    } catch (Exception ex) { close(c,CloseStatus.SERVER_ERROR); }
                }
            }
        });
    }

    @Scheduled(fixedDelay = 30000)
    public void checkSessions() {
        for (var c : clients.values()) {
            if (System.nanoTime()-c.lastPong > TimeUnit.SECONDS.toNanos(90)) { close(c,CloseStatus.GOING_AWAY); continue; }
            try { access.validate(c.actor); synchronized(c) { c.socket.sendMessage(new PingMessage()); } }
            catch (IOException e) { close(c,CloseStatus.SERVER_ERROR); }
            catch (ResponseStatusException ex) {
                close(c, ex.getStatusCode().value() == 401 ? new CloseStatus(4401,"Session expirée") : CloseStatus.SERVER_ERROR);
            }
        }
    }
    private void close(Client c, CloseStatus reason) {
        clients.remove(c.socket.getId());
        try { c.socket.close(reason); } catch (IOException ignored) { }
    }
    @Override public void afterConnectionClosed(WebSocketSession s, CloseStatus status) { clients.remove(s.getId()); }
    @PreDestroy public void stop() {
        dispatch.shutdownNow();
        clients.values().forEach(c -> close(c, CloseStatus.GOING_AWAY));
    }
}
