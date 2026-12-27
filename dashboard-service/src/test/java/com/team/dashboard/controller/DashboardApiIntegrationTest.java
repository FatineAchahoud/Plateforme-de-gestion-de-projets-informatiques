package com.team.dashboard.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.team.dashboard.client.IssueClient;
import com.team.dashboard.client.ProjectClient;
import com.team.dashboard.client.TaskClient;
import com.team.dashboard.dto.IssueStatsInfo;
import com.team.dashboard.dto.MemberInfo;
import com.team.dashboard.dto.ProjectInfo;
import com.team.dashboard.dto.TaskInfo;
import com.team.dashboard.exception.DashboardException;
import com.team.dashboard.exception.ServiceUnavailableException;

/*
 * Test d'intégration : vrai serveur Spring + vrai JSON ; seuls les trois autres services sont des doublures.
 * Il prouve ce que dashboard-service RENVOIE, pas que les vrais services répondent comme prévu.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class DashboardApiIntegrationTest {

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private ProjectClient projectClient;
    @MockitoBean
    private TaskClient taskClient;
    @MockitoBean
    private IssueClient issueClient;

    @BeforeEach
    void setUp() {
        when(projectClient.getProject(argThat(user -> user != null && user.userId() == 1L), eq(10L)))
                .thenReturn(new ProjectInfo(10L, "Tesserae", "IN_PROGRESS", null, "ADMIN", 2L));
        when(projectClient.getProject(argThat(user -> user != null && user.userId() == 2L), eq(10L)))
                .thenReturn(new ProjectInfo(10L, "Tesserae", "IN_PROGRESS", null, "USER", 2L));
        when(projectClient.getMembers(any(), eq(10L))).thenReturn(List.of(
                new MemberInfo(1L, null, "ADMIN"), new MemberInfo(2L, null, "USER")));
        when(taskClient.getTasks(any(), eq(10L))).thenReturn(List.of(
                new TaskInfo(1L, "A", "DONE", 1L, null, 10L), new TaskInfo(2L, "B", "TO_DO", 2L, null, 10L)));
        when(issueClient.getStats(any(), eq(10L))).thenReturn(
                new IssueStatsInfo(1, 1, Map.of("OPEN", 1L), Map.of("HIGH", 1L), Map.of("BUG", 1L)));
    }

    @Test
    void adminReceivesPerMemberFigures() throws Exception {
        mvc.perform(get("/api/dashboard/projects/10").header("X-User-Id", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tasks.total").value(2))
                .andExpect(jsonPath("$.tasks.progressPercent").value(50))
                .andExpect(jsonPath("$.tasksPerMember.length()").value(2))
                .andExpect(jsonPath("$.demo").value(false))
                .andExpect(jsonPath("$.issuesByPriority.HIGH").value(1));
    }

    @Test
    void userDoesNotReceivePerMemberFigures() throws Exception {
        mvc.perform(get("/api/dashboard/projects/10").header("X-User-Id", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tasksPerMember").doesNotExist())
                .andExpect(jsonPath("$.myTasks.total").value(1))
                .andExpect(jsonPath("$.tasks.total").value(2));
    }

    @Test
    void taskServiceDownGivesTasksAvailableFalse() throws Exception {
        when(taskClient.getTasks(any(), eq(10L))).thenThrow(new ServiceUnavailableException("task-service est injoignable"));

        mvc.perform(get("/api/dashboard/projects/10").header("X-User-Id", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tasksAvailable").value(false))
                .andExpect(jsonPath("$.demo").value(false))
                .andExpect(jsonPath("$.issuesAvailable").value(true));
    }

    @Test
    void nonMemberGets403AsJsonMessage() throws Exception {
        when(projectClient.getProject(argThat(user -> user != null && user.userId() == 99L), anyLong()))
                .thenThrow(new DashboardException(HttpStatus.FORBIDDEN, "Tu n'es pas membre de ce projet"));

        mvc.perform(get("/api/dashboard/projects/10").header("X-User-Id", "99"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("Tu n'es pas membre de ce projet"));
    }

    @Test
    void projectServiceDownGives502() throws Exception {
        when(projectClient.getMyProjects(any()))
                .thenThrow(new DashboardException(HttpStatus.BAD_GATEWAY, "project-service est injoignable"));

        mvc.perform(get("/api/dashboard/overview").header("X-User-Id", "1"))
                .andExpect(status().isBadGateway())
                .andExpect(jsonPath("$.message").value("project-service est injoignable"));
    }

    @Test
    void withoutIdentityGives401() throws Exception {
        mvc.perform(get("/api/dashboard/overview"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").exists());
    }
}
