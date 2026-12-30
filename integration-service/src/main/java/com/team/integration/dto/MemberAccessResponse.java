package com.team.integration.dto;

/* Réponse de GET /api/internal/projects/{projectId}/members/{userId}/access (project-service) : on ne lit que ce champ */
public record MemberAccessResponse(boolean member) {
}
