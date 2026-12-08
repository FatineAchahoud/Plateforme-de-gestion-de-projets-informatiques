package com.team.integration.service;

import java.time.Instant;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import com.team.integration.dto.CreateIssueRequest;
import com.team.integration.dto.IssueResponse;
import com.team.integration.dto.LinkTaskIssueRequest;
import com.team.integration.dto.TaskIssueLinkResponse;
import com.team.integration.entity.TaskIssueLink;
import com.team.integration.exception.IntegrationException;
import com.team.integration.repository.TaskIssueLinkRepository;
import com.team.integration.security.CurrentUser;

@Service
public class TaskIssueService {

    private final TaskIssueLinkRepository taskIssueLinkRepository;
    private final ProjectGithubService projectGithubService;
    private final ProjectAccessService projectAccessService;

    public TaskIssueService(TaskIssueLinkRepository taskIssueLinkRepository,
                            ProjectGithubService projectGithubService,
                            ProjectAccessService projectAccessService) {
        this.taskIssueLinkRepository = taskIssueLinkRepository;
        this.projectGithubService = projectGithubService;
        this.projectAccessService = projectAccessService;
    }

    /* Crée une nouvelle issue GitHub pour la tâche, puis enregistre le lien */
    public TaskIssueLinkResponse createIssueForTask(CurrentUser user, Long projectId, Long taskId,
                                                    CreateIssueRequest request) {
        projectAccessService.requireMember(user, projectId);
        ensureNotLinked(taskId);
        IssueResponse issue = projectGithubService.createIssue(user, projectId, request);
        return toResponse(save(user, projectId, taskId, issue), issue.title(), issue.state());
    }

    /* Lie la tâche à une issue qui existe déjà (#n) */
    public TaskIssueLinkResponse linkExistingIssue(CurrentUser user, Long projectId, Long taskId,
                                                   LinkTaskIssueRequest request) {
        if (request == null || request.issueNumber() == null) {
            throw new IntegrationException(HttpStatus.BAD_REQUEST, "issueNumber est obligatoire");
        }
        projectAccessService.requireMember(user, projectId);
        ensureNotLinked(taskId);
        IssueResponse issue = projectGithubService.getIssue(user, projectId, request.issueNumber());
        return toResponse(save(user, projectId, taskId, issue), issue.title(), issue.state());
    }

    /* L'issue de la tâche, avec son titre et son état ACTUELS lus chez GitHub */
    public TaskIssueLinkResponse getTaskIssue(CurrentUser user, Long projectId, Long taskId) {
        projectAccessService.requireMember(user, projectId);
        TaskIssueLink link = findLink(projectId, taskId);
        IssueResponse issue = projectGithubService.getIssue(user, projectId, link.getIssueNumber());
        return toResponse(link, issue.title(), issue.state());
    }

    /* Retire le lien (l'issue reste sur GitHub) */
    public void unlink(CurrentUser user, Long projectId, Long taskId) {
        projectAccessService.requireMember(user, projectId);
        taskIssueLinkRepository.delete(findLink(projectId, taskId));
    }

    /* Toutes les liaisons du projet, sans appeler GitHub (pour marquer les tâches dans une liste) */
    public List<TaskIssueLinkResponse> listForProject(CurrentUser user, Long projectId) {
        projectAccessService.requireMember(user, projectId);
        return taskIssueLinkRepository.findByProjectId(projectId).stream()
                .map(link -> toResponse(link, link.getIssueTitle(), null))
                .toList();
    }

    private void ensureNotLinked(Long taskId) {
        if (taskIssueLinkRepository.findByTaskId(taskId).isPresent()) {
            throw new IntegrationException(HttpStatus.CONFLICT, "Cette tâche est déjà liée à une issue");
        }
    }

    /* Le lien doit exister ET appartenir à ce projet : sinon on fait comme s'il n'existait pas */
    private TaskIssueLink findLink(Long projectId, Long taskId) {
        return taskIssueLinkRepository.findByTaskId(taskId)
                .filter(link -> link.getProjectId().equals(projectId))
                .orElseThrow(() -> new IntegrationException(HttpStatus.NOT_FOUND,
                        "Aucune issue liée à cette tâche"));
    }

    private TaskIssueLink save(CurrentUser user, Long projectId, Long taskId, IssueResponse issue) {
        TaskIssueLink link = new TaskIssueLink();
        link.setTaskId(taskId);
        link.setProjectId(projectId);
        link.setIssueNumber(issue.number());
        link.setIssueTitle(issue.title());
        link.setHtmlUrl(issue.htmlUrl());
        link.setLinkedByUserId(user.userId());
        link.setLinkedAt(Instant.now());
        return taskIssueLinkRepository.save(link);
    }

    private TaskIssueLinkResponse toResponse(TaskIssueLink link, String title, String state) {
        return new TaskIssueLinkResponse(
                link.getTaskId(),
                link.getProjectId(),
                link.getIssueNumber(),
                title,
                state,
                link.getHtmlUrl(),
                link.getLinkedByUserId(),
                link.getLinkedAt());
    }
}
