package com.team.project.security;

public record AuthenticatedUser(
        Long userId,
        String email,
        String globalRole
) {
    public String normalizedEmail() {
        return email == null || email.isBlank() ? null : email.trim().toLowerCase();
    }

    public String effectiveGlobalRole() {
        return globalRole == null || globalRole.isBlank() ? "USER" : globalRole.trim().toUpperCase();
    }
}
