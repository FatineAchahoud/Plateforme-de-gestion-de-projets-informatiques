package com.team.gateway.security;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.io.Encoders;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.security.SecureRandom;
import java.util.Date;

import static org.assertj.core.api.Assertions.assertThat;

class AuthenticationFilterTest {

    private static final String SECRET = randomSecret();
    private static final String OTHER_SECRET = randomSecret();

    private AuthenticationFilter filter;
    private CapturingChain chain;

    @BeforeEach
    void setUp() {
        filter = new AuthenticationFilter(new JwtService(SECRET));
        chain = new CapturingChain();
    }

    @Test
    void missingTokenIsRejected() {
        MockServerWebExchange exchange = exchange(MockServerHttpRequest.get("/api/projects"));

        filter.filter(exchange, chain).block();

        assertThat(exchange.getResponse().getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(exchange.getResponse().getBodyAsString().block()).contains("Authentication required");
        assertThat(chain.forwarded).isNull();
    }

    @Test
    void validTokenAddsUserHeaders() {
        MockServerWebExchange exchange = exchange(MockServerHttpRequest.get("/api/projects")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token(SECRET, 3600_000)));

        filter.filter(exchange, chain).block();

        HttpHeaders headers = chain.forwarded.getHeaders();
        assertThat(headers.getFirst("X-User-Id")).isEqualTo("42");
        assertThat(headers.getFirst("X-User-Role")).isEqualTo("USER");
        assertThat(headers.getFirst("X-User-Email")).isEqualTo("ali@test.com");
    }

    @Test
    void forgedUserHeadersAreReplacedByTokenValues() {
        MockServerWebExchange exchange = exchange(MockServerHttpRequest.get("/api/issues")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token(SECRET, 3600_000))
                .header("X-User-Id", "1")
                .header("X-User-Role", "ADMIN"));

        filter.filter(exchange, chain).block();

        HttpHeaders headers = chain.forwarded.getHeaders();
        assertThat(headers.get("X-User-Id")).containsExactly("42");
        assertThat(headers.get("X-User-Role")).containsExactly("USER");
    }

    @Test
    void publicPathPassesWithoutTokenAndWithoutForgedHeaders() {
        MockServerWebExchange exchange = exchange(MockServerHttpRequest.post("/api/auth/login")
                .header("X-User-Id", "1"));

        filter.filter(exchange, chain).block();

        assertThat(chain.forwarded).isNotNull();
        assertThat(chain.forwarded.getHeaders().containsKey("X-User-Id")).isFalse();
    }

    @Test
    void tokenSignedWithAnotherSecretIsRejected() {
        MockServerWebExchange exchange = exchange(MockServerHttpRequest.get("/api/projects")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token(OTHER_SECRET, 3600_000)));

        filter.filter(exchange, chain).block();

        assertThat(exchange.getResponse().getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(chain.forwarded).isNull();
    }

    @Test
    void expiredTokenIsRejected() {
        MockServerWebExchange exchange = exchange(MockServerHttpRequest.get("/api/projects")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token(SECRET, -1000)));

        filter.filter(exchange, chain).block();

        assertThat(exchange.getResponse().getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(chain.forwarded).isNull();
    }

    @Test
    void internalPathIsBlockedEvenWithValidToken() {
        MockServerWebExchange exchange = exchange(MockServerHttpRequest.get("/api/internal/projects/1/exists")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token(SECRET, 3600_000)));

        filter.filter(exchange, chain).block();

        assertThat(exchange.getResponse().getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(chain.forwarded).isNull();
    }

    private MockServerWebExchange exchange(MockServerHttpRequest.BaseBuilder<?> request) {
        return MockServerWebExchange.from(request);
    }

    private static String randomSecret() {
        byte[] bytes = new byte[32];
        new SecureRandom().nextBytes(bytes);
        return Encoders.BASE64.encode(bytes);
    }

    private String token(String secret, long validityMillis) {
        Date now = new Date();
        return Jwts.builder()
                .setSubject("ali@test.com")
                .claim("userId", 42L)
                .claim("role", "USER")
                .claim("email", "ali@test.com")
                .setIssuedAt(now)
                .setExpiration(new Date(now.getTime() + validityMillis))
                .signWith(Keys.hmacShaKeyFor(Decoders.BASE64.decode(secret)), SignatureAlgorithm.HS256)
                .compact();
    }

    private static class CapturingChain implements GatewayFilterChain {

        private ServerHttpRequest forwarded;

        @Override
        public Mono<Void> filter(ServerWebExchange exchange) {
            forwarded = exchange.getRequest();
            return Mono.empty();
        }
    }
}
