package com.team.issue.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/* Ce qu'on lit dans la réponse de project-service GET /api/projects/{id} (les autres champs sont ignorés) */
@JsonIgnoreProperties(ignoreUnknown = true)
public record ProjectAccess(Long id, String name, String currentUserRole) {
}
