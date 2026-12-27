package com.team.issue.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/* Un élément de project-service GET /api/projects/{id}/members (userEmail peut être null) */
@JsonIgnoreProperties(ignoreUnknown = true)
public record ProjectMember(Long userId, String userEmail, String projectRole) {
}
