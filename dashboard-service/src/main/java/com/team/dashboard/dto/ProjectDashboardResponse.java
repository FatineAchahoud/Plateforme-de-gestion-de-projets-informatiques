package com.team.dashboard.dto;

import java.util.List;
import java.util.Map;

/*
 * GET /api/dashboard/projects/{projectId}
 *
 * tasks          : chiffres de TOUTES les tâches du projet (visibles par tout membre)
 * myTasks        : les tâches de l'utilisateur courant
 * tasksPerMember : détail par membre, SEULEMENT pour un ADMIN du projet (null pour un USER)
 * tasksAvailable : false si task-service n'a pas répondu (les chiffres de tâches sont alors à 0)
 * demo           : true si les tâches sont des données de démonstration (jamais des données réelles)
 * issuesAvailable: false si issue-service n'a pas répondu (issuesByStatus / issuesByPriority vides)
 * warnings       : messages lisibles expliquant ce qui manque
 */
public record ProjectDashboardResponse(
        Long projectId,
        String projectName,
        String projectStatus,
        String currentUserRole,
        long memberCount,
        boolean tasksAvailable,
        boolean demo,
        TaskCounts tasks,
        TaskCounts myTasks,
        List<MemberTaskStats> tasksPerMember,
        boolean issuesAvailable,
        long totalIssues,
        long openIssues,
        Map<String, Long> issuesByStatus,
        Map<String, Long> issuesByPriority,
        List<String> warnings) {
}
