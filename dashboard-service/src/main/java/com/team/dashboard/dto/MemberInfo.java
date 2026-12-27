package com.team.dashboard.dto;

/* Un membre lu dans project-service GET /api/projects/{id}/members (userEmail peut être null) */
public record MemberInfo(Long userId, String userEmail, String projectRole) {
}
