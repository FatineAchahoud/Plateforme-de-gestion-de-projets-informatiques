package com.team.dashboard.dto;

/* Un projet lu dans project-service (GET /api/projects et /api/projects/{id}) ; les autres champs sont ignorés */
public record ProjectInfo(Long id, String name, String status, String deadline, String currentUserRole, Long memberCount) {

    public boolean isAdmin() {
        return "ADMIN".equals(currentUserRole);
    }
}
