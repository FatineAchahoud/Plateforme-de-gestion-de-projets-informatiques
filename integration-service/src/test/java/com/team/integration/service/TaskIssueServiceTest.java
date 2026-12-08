package com.team.integration.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import com.team.integration.dto.CreateIssueRequest;
import com.team.integration.dto.IssueResponse;
import com.team.integration.dto.TaskIssueLinkResponse;
import com.team.integration.entity.TaskIssueLink;
import com.team.integration.exception.IntegrationException;
import com.team.integration.repository.TaskIssueLinkRepository;
import com.team.integration.security.CurrentUser;

class TaskIssueServiceTest {

    private final CurrentUser user = new CurrentUser(1L, null);

    private TaskIssueLinkRepository repository;
    private ProjectGithubService projectGithubService;
    private TaskIssueService service;

    @BeforeEach
    void setUp() {
        repository = mock(TaskIssueLinkRepository.class);
        projectGithubService = mock(ProjectGithubService.class);
        ProjectAccessService projectAccessService = mock(ProjectAccessService.class);   /* accès toujours accordé */
        service = new TaskIssueService(repository, projectGithubService, projectAccessService);
    }

    @Test
    void taskAlreadyLinkedGivesConflictAndCreatesNoIssue() {
        when(repository.findByTaskId(7L)).thenReturn(Optional.of(link(2L)));

        assertThatThrownBy(() -> service.createIssueForTask(user, 2L, 7L, new CreateIssueRequest("Titre", null)))
                .isInstanceOf(IntegrationException.class)
                .extracting("status").isEqualTo(HttpStatus.CONFLICT);
        verify(projectGithubService, never()).createIssue(any(), any(), any());
    }

    @Test
    void linkOfAnotherProjectIsNotVisible() {
        when(repository.findByTaskId(7L)).thenReturn(Optional.of(link(99L)));

        assertThatThrownBy(() -> service.getTaskIssue(user, 2L, 7L))
                .isInstanceOf(IntegrationException.class)
                .extracting("status").isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void createIssueForTaskSavesTheLink() {
        when(repository.findByTaskId(7L)).thenReturn(Optional.empty());
        when(projectGithubService.createIssue(any(), any(), any())).thenReturn(new IssueResponse(
                5L, "Titre", "open", "aliiiimc", List.of(), 0, "https://github.com/aliiiimc/study/issues/5", null, null));
        when(repository.save(any())).thenAnswer(call -> call.getArgument(0));

        TaskIssueLinkResponse response = service.createIssueForTask(user, 2L, 7L, new CreateIssueRequest("Titre", null));

        assertThat(response.issueNumber()).isEqualTo(5L);
        assertThat(response.taskId()).isEqualTo(7L);
        assertThat(response.issueState()).isEqualTo("open");
        verify(repository).save(any());
    }

    private TaskIssueLink link(Long projectId) {
        TaskIssueLink link = new TaskIssueLink();
        link.setTaskId(7L);
        link.setProjectId(projectId);
        link.setIssueNumber(1L);
        return link;
    }
}