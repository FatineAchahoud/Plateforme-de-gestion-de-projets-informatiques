package com.team.dashboard.dto;

/* Une ligne de la vue globale : un projet et sa progression. openIssues = null si issue-service ne répond pas. */
public record ProjectProgress(
        Long projectId,
        String name,
        String status,
        String currentUserRole,
        long totalTasks,
        long doneTasks,
        long overdueTasks,
        int progressPercent,
        Long openIssues) {
}
