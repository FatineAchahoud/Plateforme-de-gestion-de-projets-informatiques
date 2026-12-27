package com.team.desktop.auth;

import java.io.IOException;
import java.time.DateTimeException;
import java.time.Instant;
import java.util.Base64;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

public record Session(String token, User user) {

    public record User(Long id, String firstName, String lastName, String email, String role) {
    }

    public Instant expiresAt() {
        String[] parts = token.split("\\.");
        if (parts.length != 3) {
            return null;
        }

        try {
            byte[] payload = Base64.getUrlDecoder().decode(parts[1]);
            JsonNode expiration = new ObjectMapper().readTree(payload).path("exp");
            if (expiration.isIntegralNumber() && expiration.canConvertToLong()) {
                return Instant.ofEpochSecond(expiration.asLong());
            }
        } catch (IOException | IllegalArgumentException | DateTimeException e) {
            return null;
        }
        return null;
    }

    @Override
    public String toString() {
        return "Session[userId=" + user.id() + "]";
    }
}
