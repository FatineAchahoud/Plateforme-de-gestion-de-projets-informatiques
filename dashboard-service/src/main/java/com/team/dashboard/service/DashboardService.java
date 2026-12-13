package com.team.dashboard.service;

import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import com.team.dashboard.client.IssueClient;
import com.team.dashboard.client.ProjectClient;
import com.team.dashboard.client.TaskClient;
import com.team.dashboard.dto.IssueStatsInfo;
import com.team.dashboard.dto.MemberInfo;
import com.team.dashboard.dto.MemberTaskStats;
import com.team.dashboard.dto.OverviewResponse;
import com.team.dashboard.dto.ProjectDashboardResponse;
import com.team.dashboard.dto.ProjectInfo;
import com.team.dashboard.dto.ProjectProgress;
import com.team.dashboard.dto.TaskCounts;
import com.team.dashboard.dto.TaskInfo;
import com.team.dashboard.exception.ServiceUnavailableException;
import com.team.dashboard.security.CurrentUser;

/*
 * Rassemble les données des autres services et calcule les statistiques (avec TaskStatistics).
 * Pas de base de données : tout est recalculé à chaque demande.
 *
 * Droits (vérifiés ICI, pas seulement dans l'écran) :
 *  - il faut être membre du projet (project-service répond 403 sinon) ;
 *  - un ADMIN du projet reçoit le détail par membre ; un USER reçoit les totaux et SES tâches seulement.
 */
@Service
public class DashboardService {

    private static final List<String> PROJECT_STATUSES =
            List.of("PLANNING", "IN_PROGRESS", "ON_HOLD", "COMPLETED", "ARCHIVED");

    private final ProjectClient projectClient;
    private final TaskClient taskClient;
    private final IssueClient issueClient;
    private final Clock clock;
    private final boolean demoTasks;

    public DashboardService(ProjectClient projectClient, TaskClient taskClient, IssueClient issueClient, Clock clock,
                            @Value("${dashboard.demo-tasks:false}") boolean demoTasks) {
        this.projectClient = projectClient;
        this.taskClient = taskClient;
        this.issueClient = issueClient;
        this.clock = clock;
        this.demoTasks = demoTasks;
    }

    /* ---------- Un projet ---------- */

    public ProjectDashboardResponse project(CurrentUser user, Long projectId) {
        LocalDate today = LocalDate.now(clock);
        List<String> warnings = new ArrayList<>();

        /* 1. Membre ? Quel rôle ? (403 / 404 / 502 levés par le client) */
        ProjectInfo project = projectClient.getProject(user, projectId);
        boolean admin = project.isAdmin();
        List<MemberInfo> members = admin ? projectClient.getMembers(user, projectId) : List.of();

        /* 2. Les tâches (si task-service répond) */
        TaskSource source = loadTasks(user, projectId, members, today, warnings);

        TaskCounts all = TaskStatistics.count(source.tasks(), today);
        TaskCounts mine = TaskStatistics.count(TaskStatistics.assignedTo(source.tasks(), user.userId()), today);
        List<MemberTaskStats> perMember = admin ? TaskStatistics.perMember(source.tasks(), members, today) : null;

        /* 3. Les problèmes (si issue-service répond) */
        IssueStatsInfo issues = null;
        try {
            issues = issueClient.getStats(user, projectId);
        } catch (ServiceUnavailableException e) {
            warnings.add(e.getMessage());
        }

        long memberCount = project.memberCount() != null ? project.memberCount() : members.size();
        return new ProjectDashboardResponse(
                project.id(),
                project.name(),
                project.status(),
                project.currentUserRole(),
                memberCount,
                source.available(),
                source.demo(),
                all,
                mine,
                perMember,
                issues != null,
                issues == null ? 0 : issues.total(),
                issues == null ? 0 : issues.open(),
                issues == null || issues.byStatus() == null ? Map.of() : issues.byStatus(),
                issues == null || issues.byPriority() == null ? Map.of() : issues.byPriority(),
                warnings);
    }

    /* ---------- Vue globale ---------- */

    public OverviewResponse overview(CurrentUser user) {
        LocalDate today = LocalDate.now(clock);
        List<String> warnings = new ArrayList<>();
        List<ProjectInfo> projects = projectClient.getMyProjects(user);

        Map<String, Long> byStatus = new LinkedHashMap<>();
        PROJECT_STATUSES.forEach(status -> byStatus.put(status, 0L));
        projects.forEach(project -> byStatus.merge(project.status() == null ? "INCONNU" : project.status(), 1L, Long::sum));

        boolean tasksAvailable = true;
        boolean demo = false;
        boolean issuesAvailable = true;
        long openIssues = 0;
        List<TaskInfo> allTasks = new ArrayList<>();
        List<TaskInfo> adminTasks = new ArrayList<>();          /* tâches des projets où il est ADMIN */
        Map<Long, MemberInfo> adminMembers = new LinkedHashMap<>();
        List<ProjectProgress> progress = new ArrayList<>();

        for (ProjectInfo project : projects) {
            List<MemberInfo> members = project.isAdmin() ? projectClient.getMembers(user, project.id()) : List.of();

            /* Si task-service est tombé, on n'insiste pas pour les projets suivants (pas d'attente inutile) */
            List<TaskInfo> tasks = List.of();
            if (tasksAvailable || demo) {
                TaskSource source = loadTasks(user, project.id(), members, today, warnings);
                tasks = source.tasks();
                if (!source.available()) {
                    tasksAvailable = false;
                }
                demo = demo || source.demo();
            }

            Long projectOpenIssues = null;
            if (issuesAvailable) {
                try {
                    projectOpenIssues = issueClient.getStats(user, project.id()).open();
                    openIssues += projectOpenIssues;
                } catch (ServiceUnavailableException e) {
                    issuesAvailable = false;
                    warnings.add(e.getMessage());
                }
            }

            allTasks.addAll(tasks);
            if (project.isAdmin()) {
                adminTasks.addAll(tasks);
                members.forEach(member -> adminMembers.putIfAbsent(member.userId(), member));
            }
            TaskCounts counts = TaskStatistics.count(tasks, today);
            progress.add(new ProjectProgress(project.id(), project.name(), project.status(), project.currentUserRole(),
                    counts.total(), counts.done(), counts.overdue(), counts.progressPercent(), projectOpenIssues));
        }

        if (!tasksAvailable && !demo) {
            /* Des projets ont pu être comptés avant la panne : on ne mélange pas chiffres partiels et réels */
            allTasks.clear();
            adminTasks.clear();
            progress.replaceAll(p -> new ProjectProgress(p.projectId(), p.name(), p.status(), p.currentUserRole(),
                    0, 0, 0, 0, p.openIssues()));
        }

        return new OverviewResponse(
                projects.size(),
                byStatus.getOrDefault("IN_PROGRESS", 0L),
                byStatus.getOrDefault("COMPLETED", 0L),
                byStatus,
                tasksAvailable,
                demo,
                TaskStatistics.count(allTasks, today),
                TaskStatistics.count(TaskStatistics.assignedTo(allTasks, user.userId()), today),
                TaskStatistics.perMember(adminTasks, new ArrayList<>(adminMembers.values()), today),
                issuesAvailable,
                issuesAvailable ? openIssues : null,
                progress,
                warnings.stream().distinct().toList());
    }

    /* ---------- Outils ---------- */

    /* Les tâches d'un projet, avec l'origine des données */
    private record TaskSource(List<TaskInfo> tasks, boolean available, boolean demo) {
    }

    private TaskSource loadTasks(CurrentUser user, Long projectId, List<MemberInfo> members, LocalDate today,
                                 List<String> warnings) {
        try {
            return new TaskSource(taskClient.getTasks(user, projectId), true, false);
        } catch (ServiceUnavailableException e) {
            warnings.add(e.getMessage());
            if (!demoTasks) {
                return new TaskSource(List.of(), false, false);
            }
            List<Long> assignees = new ArrayList<>();
            members.forEach(member -> assignees.add(member.userId()));
            if (assignees.isEmpty()) {
                assignees.add(user.userId());
            }
            warnings.add("Données de démonstration affichées à la place des tâches réelles");
            return new TaskSource(DemoTasks.forProject(projectId, assignees, today), false, true);
        }
    }
}
