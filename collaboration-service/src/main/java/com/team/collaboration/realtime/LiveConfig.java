package com.team.collaboration.realtime;

import com.team.collaboration.client.TeamServices;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.*;
import org.springframework.http.server.*;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.socket.*;
import org.springframework.web.socket.config.annotation.*;
import org.springframework.web.socket.server.HandshakeInterceptor;
import java.util.Map;

@Configuration
@EnableWebSocket
@EnableScheduling
public class LiveConfig implements WebSocketConfigurer, HandshakeInterceptor {
    private final LiveHub hub;
    private final TeamServices team;
    public LiveConfig(LiveHub hub, TeamServices team) { this.hub = hub; this.team = team; }
    @Override public void registerWebSocketHandlers(WebSocketHandlerRegistry registry) {
        registry.addHandler(hub, "/ws/collaboration").addInterceptors(this);
    }
    @Override public boolean beforeHandshake(ServerHttpRequest request, ServerHttpResponse response,
            WebSocketHandler handler, Map<String,Object> attributes) {
        try {
            attributes.put("actor", team.authenticate(request.getHeaders().getFirst(HttpHeaders.AUTHORIZATION)));
            return true;
        } catch (ResponseStatusException ex) {
            response.setStatusCode(ex.getStatusCode());
            return false;
        }
    }
    @Override public void afterHandshake(ServerHttpRequest req, ServerHttpResponse res, WebSocketHandler h, Exception e) {}
}
