package com.team.project.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.io.DecodingException;
import io.jsonwebtoken.security.Keys;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.Key;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

@Slf4j
@Service
public class JwtService {

    private final Key primarySigningKey;
    private final Key fallbackSigningKey;

    public JwtService(@Value("${jwt.secret}") String secret) {
        this.primarySigningKey = buildPrimaryKey(secret);
        this.fallbackSigningKey = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
    }

    public Optional<AuthenticatedUser> parseToken(String token) {
        Claims claims = parseClaims(token);
        if (claims == null) {
            return Optional.empty();
        }

        Long userId = extractUserId(claims);
        if (userId == null) {
            log.warn("JWT token does not contain a valid numeric userId claim or subject");
            return Optional.empty();
        }

        String email = extractEmail(claims);
        String role = extractRole(claims);
        return Optional.of(new AuthenticatedUser(userId, email, role));
    }

    public String generateToken(Long userId, String email, String role, long expirationMillis) {
        Map<String, Object> claims = new HashMap<>();
        claims.put("userId", userId);
        if (email != null) {
            claims.put("email", email);
        }
        claims.put("role", role == null ? "USER" : role);

        Date now = new Date();
        Date expiry = new Date(now.getTime() + expirationMillis);
        String subject = (email != null && !email.isBlank()) ? email : String.valueOf(userId);

        return Jwts.builder()
                .setClaims(claims)
                .setSubject(subject)
                .setIssuedAt(now)
                .setExpiration(expiry)
                .signWith(primarySigningKey, SignatureAlgorithm.HS256)
                .compact();
    }

    private Claims parseClaims(String token) {
        try {
            return Jwts.parserBuilder()
                    .setSigningKey(primarySigningKey)
                    .build()
                    .parseClaimsJws(token)
                    .getBody();
        } catch (JwtException | IllegalArgumentException primaryEx) {
            try {
                return Jwts.parserBuilder()
                        .setSigningKey(fallbackSigningKey)
                        .build()
                        .parseClaimsJws(token)
                        .getBody();
            } catch (JwtException | IllegalArgumentException fallbackEx) {
                log.debug("Invalid JWT token: {}", primaryEx.getMessage());
                return null;
            }
        }
    }

    private Key buildPrimaryKey(String secret) {
        try {
            byte[] keyBytes = Decoders.BASE64.decode(secret);
            if (keyBytes.length >= 32) {
                return Keys.hmacShaKeyFor(keyBytes);
            }
        } catch (DecodingException | IllegalArgumentException ignored) {
            // Secret is not Base64-encoded; fall back to UTF-8 bytes
        }
        return Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
    }

    private Long extractUserId(Claims claims) {
        for (String key : new String[]{"userId", "id", "uid"}) {
            Object raw = claims.get(key);
            Long parsed = toLong(raw);
            if (parsed != null) {
                return parsed;
            }
        }
        return toLong(claims.getSubject());
    }

    private String extractEmail(Claims claims) {
        Object emailClaim = claims.get("email");
        if (emailClaim instanceof String emailStr && !emailStr.isBlank()) {
            return emailStr.trim().toLowerCase();
        }
        String subject = claims.getSubject();
        if (subject != null && subject.contains("@")) {
            return subject.trim().toLowerCase();
        }
        return null;
    }

    private String extractRole(Claims claims) {
        Object roleClaim = claims.get("role");
        if (roleClaim instanceof String roleStr && !roleStr.isBlank()) {
            return roleStr.replace("ROLE_", "").trim().toUpperCase();
        }
        return "USER";
    }

    private Long toLong(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof Number number) {
            return number.longValue();
        }
        if (value instanceof String str && !str.isBlank()) {
            try {
                return Long.parseLong(str.trim());
            } catch (NumberFormatException ignored) {
                return null;
            }
        }
        return null;
    }
}
