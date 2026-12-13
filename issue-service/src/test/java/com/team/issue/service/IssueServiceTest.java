package com.team.issue.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import com.team.issue.client.ProjectServiceClient;
import com.team.issue.dto.AssignIssueRequest;
import com.team.issue.dto.CreateIssueRequest;
import com.team.issue.dto.IssueResponse;
import com.team.issue.dto.IssueStatsResponse;
import com.team.issue.dto.ProjectAccess;
import com.team.issue.dto.ProjectMember;
import com.team.issue.dto.UpdateIssueRequest;
import com.team.issue.entity.Issue;
import com.team.issue.entity.IssueCategory;
import com.team.issue.entity.IssueHistory;
import com.team.issue.entity.IssuePriority;
import com.team.issue.entity.IssueStatus;
import com.team.issue.exception.IssueException;
import com.team.issue.repository.IssueHistoryRepository;
import com.team.issue.repository.IssueRepository;
import com.team.issue.security.CurrentUser;

/*
 * IssueService avec des doublures (mocks) : pas de base de données ni de project-service réels.
 * Projet 10 : utilisateur 1 = ADMIN, 2 et 3 = USER, 99 = pas membre.
 */
class IssueServiceTest {

    private static final long PROJECT = 10L;
    private final CurrentUser admin = new CurrentUser(1L, null);
    private final CurrentUser member2 = new CurrentUser(2L, null);
    private final CurrentUser member3 = new CurrentUser(3L, null);
    private final CurrentUser stranger = new CurrentUser(99L, null);

    private IssueRepository issueRepository;
    private IssueHistoryRepository historyRepository;
    private ProjectServiceClient projectClient;
    private IssueService service;
    private final List<IssueHistory> savedHistory = new ArrayList<>();

    @BeforeEach
    void setUp() {
        issueRepository = mock(IssueRepository.class);
        historyRepository = mock(IssueHistoryRepository.class);
        projectClient = mock(ProjectServiceClient.class);
        service = new IssueService(issueRepository, historyRepository, projectClient);

        when(projectClient.getProject(any(), eq(PROJECT))).thenAnswer(call -> {
            CurrentUser user = call.getArgument(0);
            if (user.userId() == 1L) {
                return new ProjectAccess(PROJECT, "Projet", "ADMIN");
            }
            if (user.userId() == 2L || user.userId() == 3L) {
                return new ProjectAccess(PROJECT, "Projet", "USER");
            }
            throw new IssueException(HttpStatus.FORBIDDEN, "Tu n'es pas membre de ce projet");
        });
        when(projectClient.getMembers(any(), eq(PROJECT))).thenReturn(List.of(
                new ProjectMember(1L, "admin@test.ma", "ADMIN"),
                new ProjectMember(2L, null, "USER"),
                new ProjectMember(3L, "c@test.ma", "USER")));
        when(issueRepository.save(any())).thenAnswer(call -> {
            Issue issue = call.getArgument(0);
            if (issue.getId() == null) {
                issue.setId(100L);
            }
            return issue;
        });
        when(historyRepository.save(any())).thenAnswer(call -> {
            savedHistory.add(call.getArgument(0));
            return call.getArgument(0);
        });
    }

    /* ---------- Création ---------- */

    @Test
    void memberCanDeclareAnIssueWhichStartsOpenWithHistory() {
        IssueResponse created = service.create(member2,
                new CreateIssueRequest(PROJECT, "  Bug au login ", "Erreur 500", IssueCategory.BUG, null));

        assertThat(created.status()).isEqualTo(IssueStatus.OPEN);
        assertThat(created.priority()).isEqualTo(IssuePriority.MEDIUM);
        assertThat(created.reporterId()).isEqualTo(2L);
        assertThat(created.title()).isEqualTo("Bug au login");
        assertThat(created.canDelete()).isTrue();      /* le déclarant, tant que OPEN */
        assertThat(created.canAssign()).isFalse();
        assertThat(savedHistory).hasSize(1);
        assertThat(savedHistory.get(0).getField()).isEqualTo(IssueService.FIELD_CREATION);
        assertThat(savedHistory.get(0).getChangedBy()).isEqualTo(2L);
    }

    @Test
    void nonMemberCannotDeclare() {
        assertThatThrownBy(() -> service.create(stranger,
                new CreateIssueRequest(PROJECT, "Titre", null, IssueCategory.AUTRE, IssuePriority.LOW)))
                .isInstanceOf(IssueException.class)
                .extracting("status").isEqualTo(HttpStatus.FORBIDDEN);
        verify(issueRepository, never()).save(any());
    }

    @Test
    void projectServiceDownGives502AndNothingIsSaved() {
        doThrow(new IssueException(HttpStatus.BAD_GATEWAY, "project-service est injoignable"))
                .when(projectClient).getProject(any(), eq(PROJECT));

        assertThatThrownBy(() -> service.create(admin,
                new CreateIssueRequest(PROJECT, "Titre", null, IssueCategory.AUTRE, null)))
                .isInstanceOf(IssueException.class)
                .extracting("status").isEqualTo(HttpStatus.BAD_GATEWAY);
        verify(issueRepository, never()).save(any());
    }

    /* ---------- Assignation ---------- */

    @Test
    void adminAssignsAMemberAndHistoryIsWritten() {
        givenIssue(issue(IssueStatus.OPEN, 2L, null));

        IssueResponse response = service.assign(admin, 100L, new AssignIssueRequest(3L));

        assertThat(response.assigneeId()).isEqualTo(3L);
        assertThat(savedHistory).singleElement().satisfies(h -> {
            assertThat(h.getField()).isEqualTo(IssueService.FIELD_ASSIGNEE);
            assertThat(h.getOldValue()).isNull();
            assertThat(h.getNewValue()).isEqualTo("3");
            assertThat(h.getChangedBy()).isEqualTo(1L);
        });
    }

    @Test
    void simpleUserCannotAssign() {
        givenIssue(issue(IssueStatus.OPEN, 2L, null));

        assertThatThrownBy(() -> service.assign(member2, 100L, new AssignIssueRequest(2L)))
                .isInstanceOf(IssueException.class)
                .extracting("status").isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(savedHistory).isEmpty();
    }

    @Test
    void cannotAssignSomeoneWhoIsNotAMember() {
        givenIssue(issue(IssueStatus.OPEN, 2L, null));

        assertThatThrownBy(() -> service.assign(admin, 100L, new AssignIssueRequest(99L)))
                .isInstanceOf(IssueException.class)
                .extracting("status").isEqualTo(HttpStatus.BAD_REQUEST);
        verify(issueRepository, never()).save(any());
    }

    @Test
    void adminCanUnassign() {
        givenIssue(issue(IssueStatus.IN_PROGRESS, 2L, 3L));

        IssueResponse response = service.assign(admin, 100L, new AssignIssueRequest(null));

        assertThat(response.assigneeId()).isNull();
        assertThat(savedHistory.get(0).getOldValue()).isEqualTo("3");
        assertThat(savedHistory.get(0).getNewValue()).isNull();
    }

    /* ---------- Statut ---------- */

    @Test
    void assigneeCanChangeStatusAndResolvedAtIsSet() {
        givenIssue(issue(IssueStatus.IN_PROGRESS, 2L, 3L));

        IssueResponse response = service.changeStatus(member3, 100L, IssueStatus.RESOLVED);

        assertThat(response.status()).isEqualTo(IssueStatus.RESOLVED);
        assertThat(response.resolvedAt()).isNotNull();
        assertThat(savedHistory.get(0).getOldValue()).isEqualTo("IN_PROGRESS");
        assertThat(savedHistory.get(0).getNewValue()).isEqualTo("RESOLVED");
    }

    @Test
    void reopeningClearsResolvedAt() {
        Issue issue = issue(IssueStatus.RESOLVED, 2L, 3L);
        issue.setResolvedAt(LocalDateTime.now().minusDays(1));
        givenIssue(issue);

        IssueResponse response = service.changeStatus(admin, 100L, IssueStatus.OPEN);

        assertThat(response.resolvedAt()).isNull();
    }

    @Test
    void memberWhoIsNotAssignedCannotChangeStatus() {
        givenIssue(issue(IssueStatus.OPEN, 2L, 3L));

        assertThatThrownBy(() -> service.changeStatus(member2, 100L, IssueStatus.CLOSED))
                .isInstanceOf(IssueException.class)
                .extracting("status").isEqualTo(HttpStatus.FORBIDDEN);
    }

    @Test
    void sameStatusWritesNoHistory() {
        givenIssue(issue(IssueStatus.OPEN, 2L, 3L));

        service.changeStatus(admin, 100L, IssueStatus.OPEN);

        assertThat(savedHistory).isEmpty();
    }

    /* ---------- Modification ---------- */

    @Test
    void reporterEditsTextAndEachChangedFieldIsInHistory() {
        givenIssue(issue(IssueStatus.OPEN, 2L, null));

        service.update(member2, 100L,
                new UpdateIssueRequest("Nouveau titre", "Nouvelle description", IssueCategory.TECHNIQUE, IssuePriority.MEDIUM));

        assertThat(savedHistory).extracting(IssueHistory::getField)
                .containsExactly(IssueService.FIELD_TITLE, IssueService.FIELD_DESCRIPTION, IssueService.FIELD_CATEGORY);
    }

    @Test
    void onlyAdminChangesPriority() {
        givenIssue(issue(IssueStatus.OPEN, 2L, null));

        assertThatThrownBy(() -> service.update(member2, 100L,
                new UpdateIssueRequest("Titre", null, IssueCategory.BUG, IssuePriority.CRITICAL)))
                .isInstanceOf(IssueException.class)
                .extracting("status").isEqualTo(HttpStatus.FORBIDDEN);

        IssueResponse response = service.update(admin, 100L,
                new UpdateIssueRequest("Titre", null, IssueCategory.BUG, IssuePriority.CRITICAL));
        assertThat(response.priority()).isEqualTo(IssuePriority.CRITICAL);
        assertThat(savedHistory).extracting(IssueHistory::getField).containsExactly(IssueService.FIELD_PRIORITY);
    }

    @Test
    void otherMemberCannotEdit() {
        givenIssue(issue(IssueStatus.OPEN, 2L, null));

        assertThatThrownBy(() -> service.update(member3, 100L,
                new UpdateIssueRequest("Titre", null, IssueCategory.BUG, IssuePriority.MEDIUM)))
                .isInstanceOf(IssueException.class)
                .extracting("status").isEqualTo(HttpStatus.FORBIDDEN);
    }

    /* ---------- Suppression ---------- */

    @Test
    void reporterDeletesWhileOpen() {
        Issue issue = issue(IssueStatus.OPEN, 2L, null);
        givenIssue(issue);

        service.delete(member2, 100L);

        verify(historyRepository).deleteByIssueId(100L);
        verify(issueRepository).delete(issue);
    }

    @Test
    void reporterCannotDeleteOnceInProgress() {
        givenIssue(issue(IssueStatus.IN_PROGRESS, 2L, 3L));

        assertThatThrownBy(() -> service.delete(member2, 100L))
                .isInstanceOf(IssueException.class)
                .hasMessageContaining("OPEN")
                .extracting("status").isEqualTo(HttpStatus.FORBIDDEN);
        verify(issueRepository, never()).delete(any());
    }

    @Test
    void adminDeletesAnyIssue() {
        Issue issue = issue(IssueStatus.CLOSED, 2L, 3L);
        givenIssue(issue);

        service.delete(admin, 100L);

        verify(issueRepository).delete(issue);
    }

    @Test
    void unknownIssueGives404() {
        when(issueRepository.findById(555L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.get(admin, 555L))
                .isInstanceOf(IssueException.class)
                .extracting("status").isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void strangerCannotReadAnIssueOfTheProject() {
        givenIssue(issue(IssueStatus.OPEN, 2L, null));

        assertThatThrownBy(() -> service.get(stranger, 100L))
                .isInstanceOf(IssueException.class)
                .extracting("status").isEqualTo(HttpStatus.FORBIDDEN);
    }

    /* ---------- Liste et statistiques ---------- */

    @Test
    void listFiltersAndSearches() {
        Issue a = issue(IssueStatus.OPEN, 2L, null);
        a.setTitle("Crash au démarrage");
        Issue b = issue(IssueStatus.CLOSED, 2L, 3L);
        b.setId(101L);
        b.setTitle("Réunion manquée");
        b.setCategory(IssueCategory.ORGANISATION);
        when(issueRepository.findByProjectIdOrderByCreatedAtDesc(PROJECT)).thenReturn(List.of(a, b));

        assertThat(service.list(member2, PROJECT, null, null, null, null, "CRASH")).extracting(IssueResponse::id)
                .containsExactly(100L);
        assertThat(service.list(member2, PROJECT, IssueStatus.CLOSED, null, null, null, null)).extracting(IssueResponse::id)
                .containsExactly(101L);
        assertThat(service.list(member2, PROJECT, null, null, IssueCategory.ORGANISATION, 3L, null)).hasSize(1);
        assertThat(service.list(member2, PROJECT, null, IssuePriority.CRITICAL, null, null, null)).isEmpty();
    }

    @Test
    void statsCountEveryValueEvenZero() {
        Issue a = issue(IssueStatus.OPEN, 2L, null);
        Issue b = issue(IssueStatus.RESOLVED, 2L, 3L);
        b.setPriority(IssuePriority.HIGH);
        when(issueRepository.findByProjectIdOrderByCreatedAtDesc(PROJECT)).thenReturn(List.of(a, b));

        IssueStatsResponse stats = service.stats(member3, PROJECT);

        assertThat(stats.total()).isEqualTo(2);
        assertThat(stats.open()).isEqualTo(1);
        assertThat(stats.unassigned()).isEqualTo(1);
        assertThat(stats.byStatus()).containsEntry("OPEN", 1L).containsEntry("RESOLVED", 1L).containsEntry("CLOSED", 0L);
        assertThat(stats.byPriority()).containsEntry("HIGH", 1L).containsEntry("MEDIUM", 1L).containsEntry("CRITICAL", 0L);
        assertThat(stats.byCategory()).hasSize(4);
    }

    /* ---------- Outils ---------- */

    private void givenIssue(Issue issue) {
        when(issueRepository.findById(issue.getId())).thenReturn(Optional.of(issue));
    }

    private static Issue issue(IssueStatus status, Long reporterId, Long assigneeId) {
        Issue issue = new Issue();
        issue.setId(100L);
        issue.setProjectId(PROJECT);
        issue.setReporterId(reporterId);
        issue.setAssigneeId(assigneeId);
        issue.setTitle("Titre");
        issue.setCategory(IssueCategory.BUG);
        issue.setPriority(IssuePriority.MEDIUM);
        issue.setStatus(status);
        issue.setCreatedAt(LocalDateTime.now().minusDays(2));
        issue.setUpdatedAt(LocalDateTime.now().minusDays(2));
        return issue;
    }
}
