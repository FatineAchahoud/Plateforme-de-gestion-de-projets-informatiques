package com.team.integration.service;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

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

@Service
public class TaskIssueService {

    private final TaskIssueLinkRepository taskIssueLinkRepository;
    private final RepositoryLinkRepository repositoryLinkRepository;
    private final ProjectGithubService projectGithubService;
    private final ProjectAccessService projectAccessService;
    private final TaskServiceClient taskServiceClient;

    public TaskIssueService(TaskIssueLinkRepository taskIssueLinkRepository,
                            RepositoryLinkRepository repositoryLinkRepository,
                            ProjectGithubService projectGithubService,
                            ProjectAccessService projectAccessService,
                            TaskServiceClient taskServiceClient) {
        this.taskIssueLinkRepository = taskIssueLinkRepository;
        this.repositoryLinkRepository = repositoryLinkRepository;
        this.projectGithubService = projectGithubService;
        this.projectAccessService = projectAccessService;
        this.taskServiceClient = taskServiceClient;
    }

    /* Crée une nouvelle issue GitHub pour la tâche, puis enregistre le lien */
    public TaskIssueLinkResponse createIssueForTask(CurrentUser user, Long projectId, Long taskId,
                                                    CreateIssueRequest request) {
        projectAccessService.requireMember(user, projectId);
        RepositoryLink repository = requireRepository(projectId);
        TaskIssueLink link = linkToFill(projectId, taskId, repository);
        taskServiceClient.requireTaskInProject(user, projectId, taskId);   /* avant de créer quoi que ce soit sur GitHub */
        IssueResponse issue = projectGithubService.createIssue(user, projectId, request);
        return toResponse(save(link, user, projectId, taskId, repository, issue), issue.title(), issue.state());
    }

    /* Lie la tâche à une issue qui existe déjà (#n) */
    public TaskIssueLinkResponse linkExistingIssue(CurrentUser user, Long projectId, Long taskId,
                                                   LinkTaskIssueRequest request) {
        if (request == null || request.issueNumber() == null) {
            throw new IntegrationException(HttpStatus.BAD_REQUEST, "issueNumber est obligatoire");
        }
        projectAccessService.requireMember(user, projectId);
        RepositoryLink repository = requireRepository(projectId);
        TaskIssueLink link = linkToFill(projectId, taskId, repository);
        taskServiceClient.requireTaskInProject(user, projectId, taskId);   /* avant de créer quoi que ce soit sur GitHub */
        IssueResponse issue = projectGithubService.getIssue(user, projectId, request.issueNumber());
        return toResponse(save(link, user, projectId, taskId, repository, issue), issue.title(), issue.state());
    }

    /* L'issue de la tâche, avec son titre et son état ACTUELS lus chez GitHub */
    public TaskIssueLinkResponse getTaskIssue(CurrentUser user, Long projectId, Long taskId) {
        projectAccessService.requireMember(user, projectId);
        RepositoryLink repository = requireRepository(projectId);
        TaskIssueLink link = findLink(projectId, taskId);
        if (!belongsTo(link, repository)) {
            throw noLinkedIssue();
        }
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
        return currentLinks(projectId).stream()
                .map(link -> toResponse(link, link.getIssueTitle(), null))
                .toList();
    }

    /* Pour chaque tâche liée, les commits qui citent son issue : UN seul appel à GitHub pour tout le projet */
    public List<TaskCommitsResponse> listTaskCommits(CurrentUser user, Long projectId) {
        projectAccessService.requireMember(user, projectId);
        List<TaskIssueLink> links = currentLinks(projectId);
        if (links.isEmpty()) {
            return List.of();
        }
        Map<Long, List<CommitResponse>> commits = projectGithubService.findCommitsCiting(user, projectId,
                links.stream().map(TaskIssueLink::getIssueNumber).collect(Collectors.toSet()));
        return links.stream()
                .map(link -> new TaskCommitsResponse(link.getTaskId(), link.getIssueNumber(),
                        commits.getOrDefault(link.getIssueNumber(), List.of())))
                .toList();
    }

    /* Les liaisons du projet qui concernent le dépôt lié aujourd'hui */
    private List<TaskIssueLink> currentLinks(Long projectId) {
        Optional<RepositoryLink> repository = repositoryLinkRepository.findByProjectId(projectId);
        return taskIssueLinkRepository.findByProjectId(projectId).stream()
                .filter(link -> repository.isPresent() && belongsTo(link, repository.get()))
                .toList();
    }

    private RepositoryLink requireRepository(Long projectId) {
        return repositoryLinkRepository.findByProjectId(projectId)
                .orElseThrow(() -> new IntegrationException(HttpStatus.NOT_FOUND,
                        "Aucun dépôt GitHub lié à ce projet"));
    }

    /* La ligne à remplir : une nouvelle, ou celle qui pointait vers l'ANCIEN dépôt du projet (task_id est unique) */
    private TaskIssueLink linkToFill(Long projectId, Long taskId, RepositoryLink repository) {
        Optional<TaskIssueLink> existing = taskIssueLinkRepository.findByTaskId(taskId);
        if (existing.isEmpty()) {
            return new TaskIssueLink();
        }
        TaskIssueLink link = existing.get();
        if (!link.getProjectId().equals(projectId) || belongsTo(link, repository)) {
            throw new IntegrationException(HttpStatus.CONFLICT, "Cette tâche est déjà liée à une issue");
        }
        return link;
    }

    /* L'issue vient-elle du dépôt lié aujourd'hui ? Un numéro (#3) n'a de sens que dans son dépôt */
    private boolean belongsTo(TaskIssueLink link, RepositoryLink repository) {
        if (link.getGithubRepoId() != null) {
            return link.getGithubRepoId().equals(repository.getGithubRepoId());
        }
        /* Lien créé avant la colonne github_repo_id : on compare avec l'adresse de l'issue */
        return link.getHtmlUrl() != null
                && link.getHtmlUrl().startsWith("https://github.com/" + repository.getFullName() + "/");
    }

    /* Le lien doit exister ET appartenir à ce projet : sinon on fait comme s'il n'existait pas */
    private TaskIssueLink findLink(Long projectId, Long taskId) {
        return taskIssueLinkRepository.findByTaskId(taskId)
                .filter(link -> link.getProjectId().equals(projectId))
                .orElseThrow(this::noLinkedIssue);
    }

    private IntegrationException noLinkedIssue() {
        return new IntegrationException(HttpStatus.NOT_FOUND, "Aucune issue liée à cette tâche");
    }

    private TaskIssueLink save(TaskIssueLink link, CurrentUser user, Long projectId, Long taskId,
                               RepositoryLink repository, IssueResponse issue) {
        link.setTaskId(taskId);
        link.setProjectId(projectId);
        link.setGithubRepoId(repository.getGithubRepoId());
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
