package com.team.issue.service;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.team.issue.client.ProjectServiceClient;
import com.team.issue.dto.AssignIssueRequest;
import com.team.issue.dto.CreateIssueRequest;
import com.team.issue.dto.IssueHistoryResponse;
import com.team.issue.dto.IssueResponse;
import com.team.issue.dto.IssueStatsResponse;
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
 * Toute la logique des problèmes.
 * Chaque méthode : 1) demande à project-service le rôle de l'utilisateur dans le projet (403 s'il n'est pas membre),
 * 2) vérifie le droit avec IssuePermissions, 3) modifie et écrit l'historique dans la même transaction.
 */
@Service
public class IssueService {

    /* Noms des champs dans l'historique */
    public static final String FIELD_CREATION = "creation";
    public static final String FIELD_TITLE = "title";
    public static final String FIELD_DESCRIPTION = "description";
    public static final String FIELD_CATEGORY = "category";
    public static final String FIELD_PRIORITY = "priority";
    public static final String FIELD_STATUS = "status";
    public static final String FIELD_ASSIGNEE = "assignee";

    private final IssueRepository issueRepository;
    private final IssueHistoryRepository historyRepository;
    private final ProjectServiceClient projectClient;

    public IssueService(IssueRepository issueRepository, IssueHistoryRepository historyRepository,
                        ProjectServiceClient projectClient) {
        this.issueRepository = issueRepository;
        this.historyRepository = historyRepository;
        this.projectClient = projectClient;
    }

    /* ---------- Déclarer ---------- */

    /* Tout membre du projet peut déclarer un problème ; il en devient le "reporter" */
    @Transactional
    public IssueResponse create(CurrentUser user, CreateIssueRequest request) {
        String role = roleIn(user, request.projectId());

        LocalDateTime now = LocalDateTime.now();
        Issue issue = new Issue();
        issue.setProjectId(request.projectId());
        issue.setReporterId(user.userId());
        issue.setTitle(request.title().trim());
        issue.setDescription(clean(request.description()));
        issue.setCategory(request.category());
        issue.setPriority(request.priority() == null ? IssuePriority.MEDIUM : request.priority());
        issue.setStatus(IssueStatus.OPEN);
        issue.setCreatedAt(now);
        issue.setUpdatedAt(now);
        Issue saved = issueRepository.save(issue);

        record(saved.getId(), FIELD_CREATION, null, saved.getTitle(), user, now);
        return IssueResponse.from(saved, role, user.userId());
    }

    /* ---------- Lire ---------- */

    /* Les problèmes d'un projet, avec des filtres facultatifs (null = pas de filtre) */
    @Transactional(readOnly = true)
    public List<IssueResponse> list(CurrentUser user, Long projectId, IssueStatus status, IssuePriority priority,
                                    IssueCategory category, Long assigneeId, String search) {
        String role = roleIn(user, projectId);
        String text = search == null || search.isBlank() ? null : search.trim().toLowerCase(Locale.ROOT);

        return issueRepository.findByProjectIdOrderByCreatedAtDesc(projectId).stream()
                .filter(issue -> status == null || issue.getStatus() == status)
                .filter(issue -> priority == null || issue.getPriority() == priority)
                .filter(issue -> category == null || issue.getCategory() == category)
                .filter(issue -> assigneeId == null || assigneeId.equals(issue.getAssigneeId()))
                .filter(issue -> text == null || contains(issue.getTitle(), text) || contains(issue.getDescription(), text))
                .map(issue -> IssueResponse.from(issue, role, user.userId()))
                .toList();
    }

    @Transactional(readOnly = true)
    public IssueResponse get(CurrentUser user, Long issueId) {
        Issue issue = find(issueId);
        String role = roleIn(user, issue.getProjectId());
        return IssueResponse.from(issue, role, user.userId());
    }

    @Transactional(readOnly = true)
    public List<IssueHistoryResponse> history(CurrentUser user, Long issueId) {
        Issue issue = find(issueId);
        roleIn(user, issue.getProjectId());
        return historyRepository.findByIssueIdOrderByChangedAtAscIdAsc(issueId).stream()
                .map(IssueHistoryResponse::from)
                .toList();
    }

    /* Les compteurs d'un projet (utilisés aussi par dashboard-service) */
    @Transactional(readOnly = true)
    public IssueStatsResponse stats(CurrentUser user, Long projectId) {
        roleIn(user, projectId);
        List<Issue> issues = issueRepository.findByProjectIdOrderByCreatedAtDesc(projectId);

        Map<String, Long> byStatus = new LinkedHashMap<>();
        for (IssueStatus value : IssueStatus.values()) {
            byStatus.put(value.name(), issues.stream().filter(i -> i.getStatus() == value).count());
        }
        Map<String, Long> byPriority = new LinkedHashMap<>();
        for (IssuePriority value : IssuePriority.values()) {
            byPriority.put(value.name(), issues.stream().filter(i -> i.getPriority() == value).count());
        }
        Map<String, Long> byCategory = new LinkedHashMap<>();
        for (IssueCategory value : IssueCategory.values()) {
            byCategory.put(value.name(), issues.stream().filter(i -> i.getCategory() == value).count());
        }
        long open = issues.stream().filter(i -> !i.getStatus().isFinished()).count();
        long unassigned = issues.stream().filter(i -> i.getAssigneeId() == null).count();

        return new IssueStatsResponse(projectId, issues.size(), open, unassigned, byStatus, byPriority, byCategory);
    }

    /* ---------- Modifier ---------- */

    /* Titre, description, catégorie : ADMIN ou déclarant. Priorité : ADMIN seulement. */
    @Transactional
    public IssueResponse update(CurrentUser user, Long issueId, UpdateIssueRequest request) {
        Issue issue = find(issueId);
        String role = roleIn(user, issue.getProjectId());
        IssuePermissions rights = rightsOn(issue, role, user);

        if (!rights.canEdit()) {
            throw forbidden("Seul l'administrateur du projet ou l'auteur du problème peut le modifier");
        }
        if (request.priority() != issue.getPriority() && !rights.canChangePriority()) {
            throw forbidden("Seul l'administrateur du projet peut changer la priorité");
        }

        LocalDateTime now = LocalDateTime.now();
        String title = request.title().trim();
        String description = clean(request.description());

        boolean changed = false;
        if (!title.equals(issue.getTitle())) {
            record(issueId, FIELD_TITLE, issue.getTitle(), title, user, now);
            issue.setTitle(title);
            changed = true;
        }
        if (!Objects.equals(description, issue.getDescription())) {
            record(issueId, FIELD_DESCRIPTION, issue.getDescription(), description, user, now);
            issue.setDescription(description);
            changed = true;
        }
        if (request.category() != issue.getCategory()) {
            record(issueId, FIELD_CATEGORY, issue.getCategory().name(), request.category().name(), user, now);
            issue.setCategory(request.category());
            changed = true;
        }
        if (request.priority() != issue.getPriority()) {
            record(issueId, FIELD_PRIORITY, issue.getPriority().name(), request.priority().name(), user, now);
            issue.setPriority(request.priority());
            changed = true;
        }
        if (changed) {
            issue.setUpdatedAt(now);
            issue = issueRepository.save(issue);
        }
        return IssueResponse.from(issue, role, user.userId());
    }

    /* Assigner à un membre du projet (ou retirer l'assignation avec null) : ADMIN seulement */
    @Transactional
    public IssueResponse assign(CurrentUser user, Long issueId, AssignIssueRequest request) {
        Issue issue = find(issueId);
        String role = roleIn(user, issue.getProjectId());
        if (!rightsOn(issue, role, user).canAssign()) {
            throw forbidden("Seul l'administrateur du projet peut assigner un problème");
        }

        Long newAssignee = request == null ? null : request.assigneeId();
        if (newAssignee != null) {
            boolean isMember = projectClient.getMembers(user, issue.getProjectId()).stream()
                    .anyMatch(member -> newAssignee.equals(member.userId()));
            if (!isMember) {
                throw new IssueException(HttpStatus.BAD_REQUEST,
                        "L'utilisateur " + newAssignee + " n'est pas membre de ce projet");
            }
        }
        if (Objects.equals(newAssignee, issue.getAssigneeId())) {
            return IssueResponse.from(issue, role, user.userId());   /* rien ne change */
        }

        LocalDateTime now = LocalDateTime.now();
        record(issueId, FIELD_ASSIGNEE, text(issue.getAssigneeId()), text(newAssignee), user, now);
        issue.setAssigneeId(newAssignee);
        issue.setUpdatedAt(now);
        Issue saved = issueRepository.save(issue);
        return IssueResponse.from(saved, role, user.userId());
    }

    /* Changer le statut : ADMIN ou membre assigné. resolvedAt suit le statut. */
    @Transactional
    public IssueResponse changeStatus(CurrentUser user, Long issueId, IssueStatus newStatus) {
        Issue issue = find(issueId);
        String role = roleIn(user, issue.getProjectId());
        if (!rightsOn(issue, role, user).canChangeStatus()) {
            throw forbidden("Seul l'administrateur du projet ou le membre assigné peut changer le statut");
        }
        if (newStatus == issue.getStatus()) {
            return IssueResponse.from(issue, role, user.userId());
        }

        LocalDateTime now = LocalDateTime.now();
        record(issueId, FIELD_STATUS, issue.getStatus().name(), newStatus.name(), user, now);
        issue.setStatus(newStatus);
        if (newStatus.isFinished()) {
            if (issue.getResolvedAt() == null) {
                issue.setResolvedAt(now);   /* première fois qu'il est traité */
            }
        } else {
            issue.setResolvedAt(null);      /* rouvert */
        }
        issue.setUpdatedAt(now);
        Issue saved = issueRepository.save(issue);
        return IssueResponse.from(saved, role, user.userId());
    }

    /* Supprimer : ADMIN, ou le déclarant tant que le problème est OPEN. L'historique part avec lui. */
    @Transactional
    public void delete(CurrentUser user, Long issueId) {
        Issue issue = find(issueId);
        String role = roleIn(user, issue.getProjectId());
        IssuePermissions rights = rightsOn(issue, role, user);
        if (!rights.canDelete()) {
            if (rights.isReporter()) {
                throw forbidden("Tu ne peux supprimer ton problème que tant qu'il est au statut OPEN");
            }
            throw forbidden("Seul l'administrateur du projet ou l'auteur du problème peut le supprimer");
        }
        historyRepository.deleteByIssueId(issueId);
        issueRepository.delete(issue);
    }

    /* ---------- Outils ---------- */

    private Issue find(Long issueId) {
        return issueRepository.findById(issueId)
                .orElseThrow(() -> new IssueException(HttpStatus.NOT_FOUND, "Problème introuvable : " + issueId));
    }

    /* Rôle de l'utilisateur dans le projet (403 / 404 / 502 levés par le client) */
    private String roleIn(CurrentUser user, Long projectId) {
        return projectClient.getProject(user, projectId).currentUserRole();
    }

    private IssuePermissions rightsOn(Issue issue, String role, CurrentUser user) {
        return new IssuePermissions(role, user.userId(), issue.getReporterId(), issue.getAssigneeId(), issue.getStatus());
    }

    private void record(Long issueId, String field, String oldValue, String newValue, CurrentUser user,
                        LocalDateTime when) {
        historyRepository.save(new IssueHistory(issueId, field, oldValue, newValue, user.userId(), when));
    }

    private static IssueException forbidden(String message) {
        return new IssueException(HttpStatus.FORBIDDEN, message);
    }

    private static boolean contains(String value, String lowerText) {
        return value != null && value.toLowerCase(Locale.ROOT).contains(lowerText);
    }

    private static String clean(String text) {
        return text == null || text.isBlank() ? null : text.trim();
    }

    private static String text(Long value) {
        return value == null ? null : String.valueOf(value);
    }
}
