package com.team.dashboard.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import com.team.dashboard.client.IssueClient;
import com.team.dashboard.client.ProjectClient;
import com.team.dashboard.client.TaskClient;
import com.team.dashboard.dto.IssueStatsInfo;
import com.team.dashboard.dto.MemberInfo;
import com.team.dashboard.dto.OverviewResponse;
import com.team.dashboard.dto.ProjectDashboardResponse;
import com.team.dashboard.dto.ProjectInfo;
import com.team.dashboard.dto.TaskInfo;
import com.team.dashboard.exception.DashboardException;
import com.team.dashboard.exception.ServiceUnavailableException;
import com.team.dashboard.security.CurrentUser;

/*
 * DashboardService avec des doublures des trois services.
 * Aujourd'hui = 11/12/2026. Projet 10 : utilisateur 1 ADMIN, 2 USER. Projet 20 : utilisateur 1 USER.
 */
class DashboardServiceTest {

    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-11T10:00:00Z"), ZoneId.of("UTC"));

    private final CurrentUser admin = new CurrentUser(1L, null);
    private final CurrentUser user2 = new CurrentUser(2L, null);

    private ProjectClient projectClient;
    private TaskClient taskClient;
    private IssueClient issueClient;

    private final List<TaskInfo> tasks = List.of(
            new TaskInfo(1L, "A", "DONE", 1L, "2026-12-01", 10L),
            new TaskInfo(2L, "B", "TO_DO", 2L, "2026-12-05", 10L),     /* en retard */
            new TaskInfo(3L, "C", "IN_REVIEW", 2L, "2026-12-20", 10L),
            new TaskInfo(4L, "D", "IN_PROGRESS", null, null, 10L));
    private final IssueStatsInfo issueStats = new IssueStatsInfo(3, 2,
            Map.of("OPEN", 2L, "RESOLVED", 1L), Map.of("HIGH", 1L, "LOW", 2L), Map.of("BUG", 3L));

    @BeforeEach
    void setUp() {
        projectClient = mock(ProjectClient.class);
        taskClient = mock(TaskClient.class);
        issueClient = mock(IssueClient.class);

        when(projectClient.getProject(eq(admin), eq(10L))).thenReturn(project(10L, "IN_PROGRESS", "ADMIN"));
        when(projectClient.getProject(eq(user2), eq(10L))).thenReturn(project(10L, "IN_PROGRESS", "USER"));
        when(projectClient.getMembers(any(), eq(10L))).thenReturn(List.of(
                new MemberInfo(1L, "admin@test.ma", "ADMIN"), new MemberInfo(2L, "b@test.ma", "USER")));
        when(taskClient.getTasks(any(), eq(10L))).thenReturn(tasks);
        when(issueClient.getStats(any(), eq(10L))).thenReturn(issueStats);
    }

    private DashboardService service(boolean demo) {
        return new DashboardService(projectClient, taskClient, issueClient, CLOCK, demo);
    }

    private static ProjectInfo project(Long id, String status, String role) {
        return new ProjectInfo(id, "Projet " + id, status, null, role, 2L);
    }

    /* ---------- Un projet ---------- */

    @Test
    void adminGetsTotalsAndPerMemberBreakdown() {
        ProjectDashboardResponse response = service(false).project(admin, 10L);

        assertThat(response.tasksAvailable()).isTrue();
        assertThat(response.demo()).isFalse();
        assertThat(response.tasks().total()).isEqualTo(4);
        assertThat(response.tasks().done()).isEqualTo(1);
        assertThat(response.tasks().inProgress()).isEqualTo(2);
        assertThat(response.tasks().notStarted()).isEqualTo(1);
        assertThat(response.tasks().overdue()).isEqualTo(1);
        assertThat(response.tasks().progressPercent()).isEqualTo(25);
        assertThat(response.tasksPerMember()).isNotNull();
        assertThat(response.tasksPerMember()).extracting(stats -> stats.userId()).containsExactly(1L, 2L, null);
        assertThat(response.issuesAvailable()).isTrue();
        assertThat(response.issuesByPriority()).containsEntry("LOW", 2L);
        assertThat(response.openIssues()).isEqualTo(2);
    }

    @Test
    void simpleUserGetsTotalsAndOnlyHisOwnTasks() {
        ProjectDashboardResponse response = service(false).project(user2, 10L);

        assertThat(response.tasksPerMember()).as("pas de détail des autres membres").isNull();
        assertThat(response.tasks().total()).isEqualTo(4);
        assertThat(response.myTasks().total()).isEqualTo(2);
        assertThat(response.myTasks().overdue()).isEqualTo(1);
        verify(projectClient, never()).getMembers(any(), anyLong());
    }

    @Test
    void taskServiceDownKeepsProjectAndIssueStatistics() {
        when(taskClient.getTasks(any(), eq(10L))).thenThrow(new ServiceUnavailableException("task-service est injoignable"));

        ProjectDashboardResponse response = service(false).project(admin, 10L);

        assertThat(response.tasksAvailable()).isFalse();
        assertThat(response.demo()).isFalse();
        assertThat(response.tasks().total()).isZero();
        assertThat(response.tasks().progressPercent()).isZero();
        assertThat(response.issuesAvailable()).isTrue();
        assertThat(response.totalIssues()).isEqualTo(3);
        assertThat(response.projectName()).isEqualTo("Projet 10");
        assertThat(response.warnings()).contains("task-service est injoignable");
    }

    @Test
    void demoModeIsOffByDefaultAndClearlyMarkedWhenOn() {
        when(taskClient.getTasks(any(), eq(10L))).thenThrow(new ServiceUnavailableException("task-service est injoignable"));

        ProjectDashboardResponse response = service(true).project(admin, 10L);

        assertThat(response.demo()).isTrue();
        assertThat(response.tasksAvailable()).as("les vraies tâches restent indisponibles").isFalse();
        assertThat(response.tasks().total()).isPositive();
        assertThat(response.warnings()).anyMatch(text -> text.contains("démonstration"));
    }

    @Test
    void issueServiceDownKeepsTaskStatistics() {
        when(issueClient.getStats(any(), eq(10L))).thenThrow(new ServiceUnavailableException("issue-service est injoignable"));

        ProjectDashboardResponse response = service(false).project(admin, 10L);

        assertThat(response.issuesAvailable()).isFalse();
        assertThat(response.issuesByPriority()).isEmpty();
        assertThat(response.tasks().total()).isEqualTo(4);
    }

    @Test
    void nonMemberIsRefused() {
        CurrentUser stranger = new CurrentUser(99L, null);
        when(projectClient.getProject(eq(stranger), eq(10L)))
                .thenThrow(new DashboardException(HttpStatus.FORBIDDEN, "Tu n'es pas membre de ce projet"));

        assertThatThrownBy(() -> service(false).project(stranger, 10L))
                .isInstanceOf(DashboardException.class)
                .extracting("status").isEqualTo(HttpStatus.FORBIDDEN);
        verify(taskClient, never()).getTasks(any(), anyLong());
    }

    @Test
    void projectWithoutTasksShowsZeroPercent() {
        when(taskClient.getTasks(any(), eq(10L))).thenReturn(List.of());

        ProjectDashboardResponse response = service(false).project(admin, 10L);

        assertThat(response.tasks().total()).isZero();
        assertThat(response.tasks().progressPercent()).isZero();
        assertThat(response.tasksAvailable()).isTrue();
    }

    /* ---------- Vue globale ---------- */

    @Test
    void overviewCountsProjectsAndMemberActivityOnlyFromAdminProjects() {
        when(projectClient.getMyProjects(admin)).thenReturn(List.of(
                project(10L, "IN_PROGRESS", "ADMIN"), project(20L, "COMPLETED", "USER")));
        when(taskClient.getTasks(any(), eq(20L))).thenReturn(List.of(
                new TaskInfo(9L, "Z", "DONE", 5L, null, 20L), new TaskInfo(8L, "Y", "DONE", 1L, null, 20L)));
        when(issueClient.getStats(any(), eq(20L))).thenReturn(new IssueStatsInfo(1, 1, Map.of(), Map.of(), Map.of()));

        OverviewResponse overview = service(false).overview(admin);

        assertThat(overview.totalProjects()).isEqualTo(2);
        assertThat(overview.inProgressProjects()).isEqualTo(1);
        assertThat(overview.completedProjects()).isEqualTo(1);
        assertThat(overview.tasks().total()).isEqualTo(6);
        assertThat(overview.tasks().progressPercent()).isEqualTo(50);
        assertThat(overview.myTasks().total()).isEqualTo(2);
        assertThat(overview.openIssues()).isEqualTo(3);
        /* L'utilisateur 5 n'apparaît que dans le projet 20 où l'on est USER : pas dans l'activité des membres */
        assertThat(overview.memberActivity()).extracting(stats -> stats.userId()).doesNotContain(5L);
        assertThat(overview.projects()).hasSize(2);
        verify(projectClient, never()).getMembers(any(), eq(20L));
    }

    @Test
    void overviewStopsCallingTaskServiceOnceItIsDown() {
        when(projectClient.getMyProjects(admin)).thenReturn(List.of(
                project(10L, "IN_PROGRESS", "ADMIN"), project(20L, "PLANNING", "USER")));
        when(taskClient.getTasks(any(), anyLong())).thenThrow(new ServiceUnavailableException("task-service est injoignable"));
        when(issueClient.getStats(any(), eq(20L))).thenReturn(new IssueStatsInfo(0, 0, Map.of(), Map.of(), Map.of()));

        OverviewResponse overview = service(false).overview(admin);

        assertThat(overview.tasksAvailable()).isFalse();
        assertThat(overview.tasks().total()).isZero();
        assertThat(overview.totalProjects()).isEqualTo(2);
        assertThat(overview.issuesAvailable()).isTrue();
        verify(taskClient, times(1)).getTasks(any(), anyLong());
    }

    @Test
    void overviewWithNoProjectIsEmptyButValid() {
        when(projectClient.getMyProjects(admin)).thenReturn(List.of());

        OverviewResponse overview = service(false).overview(admin);

        assertThat(overview.totalProjects()).isZero();
        assertThat(overview.tasks().progressPercent()).isZero();
        assertThat(overview.openIssues()).isZero();
    }
}
