package com.team.integration.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.same;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import com.team.integration.client.TaskServiceClient;
import com.team.integration.dto.CommitResponse;
import com.team.integration.dto.CreateIssueRequest;
import com.team.integration.dto.IssueResponse;
import com.team.integration.dto.LinkTaskIssueRequest;
import com.team.integration.dto.TaskCommitsResponse;
import com.team.integration.dto.TaskIssueLinkResponse;
import com.team.integration.entity.RepositoryLink;
import com.team.integration.entity.TaskIssueLink;
import com.team.integration.exception.IntegrationException;
import com.team.integration.repository.RepositoryLinkRepository;
import com.team.integration.repository.TaskIssueLinkRepository;
import com.team.integration.security.CurrentUser;

class TaskIssueServiceTest {

    private static final Long STUDY = 100L;   /* le dépôt lié au projet pendant les tests */
    private static final Long OLD_REPO = 200L;

    private final CurrentUser user = new CurrentUser(1L, null);

    private TaskIssueLinkRepository repository;
    private RepositoryLinkRepository repositoryLinks;
    private ProjectGithubService projectGithubService;
    private TaskServiceClient taskServiceClient;
    private TaskIssueService service;

    @BeforeEach
    void setUp() {
        repository = mock(TaskIssueLinkRepository.class);
        repositoryLinks = mock(RepositoryLinkRepository.class);
        projectGithubService = mock(ProjectGithubService.class);
        taskServiceClient = mock(TaskServiceClient.class);   /* toutes les tâches sont valides par défaut */
        ProjectAccessService projectAccessService = mock(ProjectAccessService.class);   /* accès toujours accordé */
        service = new TaskIssueService(repository, repositoryLinks, projectGithubService, projectAccessService,
                taskServiceClient);

        RepositoryLink study = new RepositoryLink();
        study.setProjectId(2L);
        study.setGithubRepoId(STUDY);
        study.setFullName("aliiiimc/study");
        when(repositoryLinks.findByProjectId(2L)).thenReturn(Optional.of(study));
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
        when(projectGithubService.createIssue(any(), any(), any())).thenReturn(issue(5L));
        when(repository.save(any())).thenAnswer(call -> call.getArgument(0));

        TaskIssueLinkResponse response = service.createIssueForTask(user, 2L, 7L, new CreateIssueRequest("Titre", null));

        assertThat(response.issueNumber()).isEqualTo(5L);
        assertThat(response.taskId()).isEqualTo(7L);
        assertThat(response.issueState()).isEqualTo("open");
        verify(repository).save(argThat(saved -> STUDY.equals(saved.getGithubRepoId())));
    }

    /* Le projet est passé d'un ancien dépôt à "study" : l'issue #1 de study n'a rien à voir avec la tâche */
    @Test
    void linkToThePreviousRepositoryIsNotVisible() {
        TaskIssueLink old = link(2L);
        old.setGithubRepoId(OLD_REPO);
        when(repository.findByTaskId(7L)).thenReturn(Optional.of(old));
        when(repository.findByProjectId(2L)).thenReturn(List.of(old));
        when(projectGithubService.getIssue(any(), any(), any())).thenReturn(issue(1L));

        assertThatThrownBy(() -> service.getTaskIssue(user, 2L, 7L))
                .isInstanceOf(IntegrationException.class)
                .extracting("status").isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(service.listForProject(user, 2L)).isEmpty();
    }

    @Test
    void taskLinkedToThePreviousRepositoryCanBeLinkedAgain() {
        TaskIssueLink old = link(2L);
        old.setGithubRepoId(OLD_REPO);
        when(repository.findByTaskId(7L)).thenReturn(Optional.of(old));
        when(projectGithubService.getIssue(any(), any(), any())).thenReturn(issue(5L));
        when(repository.save(any())).thenAnswer(call -> call.getArgument(0));

        service.linkExistingIssue(user, 2L, 7L, new LinkTaskIssueRequest(5L));

        /* même ligne réutilisée : task_id est unique en base */
        verify(repository).save(same(old));
        assertThat(old.getGithubRepoId()).isEqualTo(STUDY);
        assertThat(old.getIssueNumber()).isEqualTo(5L);
    }

    /* Les liens créés avant la colonne github_repo_id : on reconnaît le dépôt grâce à l'adresse de l'issue */
    @Test
    void oldLinksWithoutRepositoryIdAreRecognisedByTheirUrl() {
        TaskIssueLink current = link(2L);
        current.setGithubRepoId(null);
        current.setHtmlUrl("https://github.com/aliiiimc/study/issues/1");
        TaskIssueLink other = link(2L);
        other.setGithubRepoId(null);
        other.setHtmlUrl("https://github.com/aliiiimc/study-2/issues/1");
        when(repository.findByProjectId(2L)).thenReturn(List.of(current, other));

        assertThat(service.listForProject(user, 2L)).extracting(TaskIssueLinkResponse::htmlUrl)
                .containsExactly("https://github.com/aliiiimc/study/issues/1");
    }

    @Test
    void unknownTaskCreatesNoIssueOnGithub() {
        when(repository.findByTaskId(7L)).thenReturn(Optional.empty());
        doThrow(new IntegrationException(HttpStatus.NOT_FOUND, "La tâche 7 n'existe pas"))
                .when(taskServiceClient).requireTaskInProject(user, 2L, 7L);

        assertThatThrownBy(() -> service.createIssueForTask(user, 2L, 7L, new CreateIssueRequest("Titre", null)))
                .isInstanceOf(IntegrationException.class);
        verify(projectGithubService, never()).createIssue(any(), any(), any());
    }

    @Test
    void taskCommitsAreGroupedByTask() {
        when(repository.findByProjectId(2L)).thenReturn(List.of(link(2L)));
        CommitResponse commit = new CommitResponse("a", "Login", "Ali", "aliiiimc", null, "https://x");
        when(projectGithubService.findCommitsCiting(user, 2L, Set.of(1L))).thenReturn(Map.of(1L, List.of(commit)));

        assertThat(service.listTaskCommits(user, 2L))
                .containsExactly(new TaskCommitsResponse(7L, 1L, List.of(commit)));
    }

    @Test
    void noLinkedTaskMeansNoCallToGithub() {
        when(repository.findByProjectId(2L)).thenReturn(List.of());

        assertThat(service.listTaskCommits(user, 2L)).isEmpty();
        verify(projectGithubService, never()).findCommitsCiting(any(), any(), any());
    }

    private IssueResponse issue(Long number) {
        return new IssueResponse(number, "Titre", "open", "aliiiimc", List.of(), 0,
                "https://github.com/aliiiimc/study/issues/" + number, null, null);
    }

    private TaskIssueLink link(Long projectId) {
        TaskIssueLink link = new TaskIssueLink();
        link.setTaskId(7L);
        link.setProjectId(projectId);
        link.setGithubRepoId(STUDY);
        link.setIssueNumber(1L);
        return link;
    }
}