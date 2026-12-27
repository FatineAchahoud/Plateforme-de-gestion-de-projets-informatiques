package com.team.desktop.dashboard;

import java.util.List;
import java.util.Map;

/* Les réponses JSON de dashboard-service (port 8084), côté client : mêmes noms de champs que les DTO du serveur */
public final class DashboardModels {

    private DashboardModels() {
    }

    /* Chiffres d'un ensemble de tâches */
    public record TaskCounts(long total, long done, long inProgress, long notStarted, long overdue, long unknown,
                             int progressPercent, Map<String, Long> byStatus, List<String> unknownStatuses) {
    }

    /* Tâches d'un membre (userId null = "Non assignées") */
    public record MemberTaskStats(Long userId, String label, long total, long done, long inProgress,
                                  long notStarted, long overdue, int progressPercent) {
    }

    /* Une ligne de la vue globale */
    public record ProjectProgress(Long projectId, String name, String status, String currentUserRole,
                                  long totalTasks, long doneTasks, long overdueTasks, int progressPercent,
                                  Long openIssues) {
    }

    /* GET /api/dashboard/projects/{projectId} ; tasksPerMember est null pour un USER */
    public record ProjectDashboard(Long projectId, String projectName, String projectStatus, String currentUserRole,
                                   long memberCount, boolean tasksAvailable, boolean demo, TaskCounts tasks,
                                   TaskCounts myTasks, List<MemberTaskStats> tasksPerMember, boolean issuesAvailable,
                                   long totalIssues, long openIssues, Map<String, Long> issuesByStatus,
                                   Map<String, Long> issuesByPriority, List<String> warnings) {
    }

    /* GET /api/dashboard/overview */
    public record Overview(long totalProjects, long inProgressProjects, long completedProjects,
                           Map<String, Long> projectsByStatus, boolean tasksAvailable, boolean demo,
                           TaskCounts tasks, TaskCounts myTasks, List<MemberTaskStats> memberActivity,
                           boolean issuesAvailable, Long openIssues, List<ProjectProgress> projects,
                           List<String> warnings) {
    }
}
