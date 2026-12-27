package com.team.desktop.dashboard;

import java.util.List;

/* Un projet lu dans project-service GET /api/projects (seuls les champs utiles au tableau de bord) */
public record ProjectSummary(Long id, String name, String status, String currentUserRole) {

    public boolean isAdmin() {
        return "ADMIN".equals(currentUserRole);
    }

    /* La page renvoyée par GET /api/projects?page=&size= */
    public record Page(List<ProjectSummary> items, boolean hasNext) {
    }
}
