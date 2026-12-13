package com.team.dashboard.dto;

import java.util.List;
import java.util.Map;

/*
 * GET /api/dashboard/overview : vue globale sur tous les projets de l'utilisateur.
 *
 * inProgressProjects = statut IN_PROGRESS ; completedProjects = statut COMPLETED (statuts de project-service).
 * tasks          : toutes les tâches de tous ses projets ; progressPercent = progression globale
 * myTasks        : ses propres tâches (son activité)
 * memberActivity : activité des membres, calculée UNIQUEMENT sur les projets où il est ADMIN
 * openIssues     : problèmes non traités (null si issue-service ne répond pas)
 */
public record OverviewResponse(
        long totalProjects,
        long inProgressProjects,
        long completedProjects,
        Map<String, Long> projectsByStatus,
        boolean tasksAvailable,
        boolean demo,
        TaskCounts tasks,
        TaskCounts myTasks,
        List<MemberTaskStats> memberActivity,
        boolean issuesAvailable,
        Long openIssues,
        List<ProjectProgress> projects,
        List<String> warnings) {
}
