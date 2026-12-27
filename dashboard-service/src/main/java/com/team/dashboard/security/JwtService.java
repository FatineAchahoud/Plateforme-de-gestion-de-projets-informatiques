package com.team.dashboard.security;

import java.nio.charset.StandardCharsets;
import java.security.Key;
import java.util.Optional;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.io.DecodingException;
import io.jsonwebtoken.security.Keys;

/* Lit l'id de l'utilisateur dans un JWT signé par auth-service (même logique que project-service) */
@Component
public class JwtService {

    private final Key primaryKey;
    private final Key fallbackKey;

    public JwtService(@Value("${jwt.secret}") String secret) {
        this.primaryKey = buildPrimaryKey(secret);
        this.fallbackKey = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
    }

    /* Renvoie l'id de l'utilisateur si le jeton est valide (signature + date), sinon vide */
    public Optional<Long> extractUserId(String token) {
        Claims claims = parse(token, primaryKey);
        if (claims == null) {
            claims = parse(token, fallbackKey);
        }
        if (claims == null) {
            return Optional.empty();
        }
        for (String name : new String[] {"userId", "id", "uid"}) {
            Long value = toLong(claims.get(name));
            if (value != null) {
                return Optional.of(value);
            }
        }
        return Optional.ofNullable(toLong(claims.getSubject()));
    }

    private Claims parse(String token, Key key) {
        try {
            return Jwts.parserBuilder().setSigningKey(key).build().parseClaimsJws(token).getBody();
        } catch (JwtException | IllegalArgumentException e) {
            return null;   /* signature fausse, jeton expiré ou mal formé */
        }
    }

    /* Clé en Base64 si possible, sinon le texte brut */
    private Key buildPrimaryKey(String secret) {
        try {
            byte[] keyBytes = Decoders.BASE64.decode(secret);
            if (keyBytes.length >= 32) {
                return Keys.hmacShaKeyFor(keyBytes);
            }
        } catch (DecodingException | IllegalArgumentException ignored) {
            // pas du Base64 : on utilise le texte brut
        }
        return Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
    }

    private Long toLong(Object value) {
        if (value instanceof Number number) {
            return number.longValue();
        }
        if (value instanceof String text && !text.isBlank()) {
            try {
                return Long.parseLong(text.trim());
            } catch (NumberFormatException ignored) {
                return null;
            }
        }
        return null;
    }
}
