package com.team.gateway.security;

import io.jsonwebtoken.Claims;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Optional;

@Component
public class AuthenticationFilter implements GlobalFilter, Ordered {

    static final String USER_ID_HEADER = "X-User-Id";
    static final String USER_ROLE_HEADER = "X-User-Role";
    static final String USER_EMAIL_HEADER = "X-User-Email";

    private static final List<String> USER_HEADERS = List.of(USER_ID_HEADER, USER_ROLE_HEADER, USER_EMAIL_HEADER);
    private static final List<String> PUBLIC_PREFIXES = List.of("/api/auth/");
    private static final List<String> BLOCKED_PREFIXES = List.of("/api/internal/");
    private static final String BEARER_PREFIX = "Bearer ";

    private final JwtService jwtService;

    public AuthenticationFilter(JwtService jwtService) {
        this.jwtService = jwtService;
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        ServerHttpRequest request = exchange.getRequest();
        String path = request.getPath().value();

        if (matches(path, BLOCKED_PREFIXES)) {
            return reject(exchange, HttpStatus.NOT_FOUND, "Unknown path");
        }

        if (matches(path, PUBLIC_PREFIXES)) {
            ServerHttpRequest cleaned = request.mutate()
                    .headers(headers -> USER_HEADERS.forEach(headers::remove))
                    .build();
            return chain.filter(exchange.mutate().request(cleaned).build());
        }

        String authHeader = request.getHeaders().getFirst(HttpHeaders.AUTHORIZATION);
        if (authHeader == null || !authHeader.startsWith(BEARER_PREFIX)) {
            return reject(exchange, HttpStatus.UNAUTHORIZED, "Authentication required");
        }

        Optional<Claims> parsed = jwtService.parse(authHeader.substring(BEARER_PREFIX.length()));
        if (parsed.isEmpty() || parsed.get().get("userId") == null) {
            return reject(exchange, HttpStatus.UNAUTHORIZED, "Invalid or expired token");
        }

        Claims claims = parsed.get();
        String userId = String.valueOf(claims.get("userId"));
        String role = claims.get("role", String.class);
        String email = claims.get("email") != null ? claims.get("email", String.class) : claims.getSubject();

        ServerHttpRequest authenticated = request.mutate()
                .headers(headers -> {
                    USER_HEADERS.forEach(headers::remove);
                    headers.set(USER_ID_HEADER, userId);
                    if (role != null) {
                        headers.set(USER_ROLE_HEADER, role);
                    }
                    if (email != null) {
                        headers.set(USER_EMAIL_HEADER, email);
                    }
                })
                .build();

        return chain.filter(exchange.mutate().request(authenticated).build());
    }

    @Override
    public int getOrder() {
        return Ordered.HIGHEST_PRECEDENCE;
    }

    private boolean matches(String path, List<String> prefixes) {
        String normalized = path.endsWith("/") ? path : path + "/";
        return prefixes.stream().anyMatch(normalized::startsWith);
    }

    private Mono<Void> reject(ServerWebExchange exchange, HttpStatus status, String message) {
        ServerHttpResponse response = exchange.getResponse();
        response.setStatusCode(status);
        response.getHeaders().setContentType(MediaType.APPLICATION_JSON);
        byte[] body = ("{\"message\":\"" + message + "\"}").getBytes(StandardCharsets.UTF_8);
        DataBuffer buffer = response.bufferFactory().wrap(body);
        return response.writeWith(Mono.just(buffer));
    }
}
