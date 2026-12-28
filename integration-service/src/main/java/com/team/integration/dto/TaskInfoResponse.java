package com.team.integration.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/* Ce qu'on lit d'une tâche de task-service : le reste de la réponse est ignoré */
@JsonIgnoreProperties(ignoreUnknown = true)
public record TaskInfoResponse(Long id, Long projectId) {
}
