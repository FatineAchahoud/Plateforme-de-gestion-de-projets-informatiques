package com.team.integration.service;

import java.util.List;
import java.util.Set;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import com.team.integration.client.GithubApiClient;
import com.team.integration.dto.BranchResponse;
import com.team.integration.dto.CommitResponse;
import com.team.integration.dto.CreateIssueRequest;
import com.team.integration.dto.GithubCommit;
import com.team.integration.dto.GithubIssue;
import com.team.integration.dto.IssueResponse;
import com.team.integration.entity.RepositoryLink;
import com.team.integration.exception.IntegrationException;
import com.team.integration.security.CurrentUser;
import org.springframework.web.client.HttpClientErrorException;

@Service
public class ProjectGithubService {

    private static final Set<String> ISSUE_STATES = Set.of("open", "closed", "all");

    private final ProjectAccessService projectAccessService;
    private final RepositoryLinkService repositoryLinkService;
    private final GithubAuthService githubAuthService;
    private final GithubApiClient githubApiClient;

    public ProjectGithubService(ProjectAccessService projectAccessService,
                                RepositoryLinkService repositoryLinkService,
                                GithubAuthService githubAuthService,
                                GithubApiClient githubApiClient) {
        this.projectAccessService = projectAccessService;
        this.repositoryLinkService = repositoryLinkService;
        this.githubAuthService = githubAuthService;
        this.githubApiClient = githubApiClient;
    }

    public List<BranchResponse> listBranches(CurrentUser user, Long projectId) {
        RepoContext ctx = open(user, projectId);
        return githubApiClient.listBranches(ctx.token(), ctx.owner(), ctx.repo()).stream()
                .map(b -> new BranchResponse(
                        b.name(),
                        b.commit() != null ? b.commit().sha() : null,
                        b.isProtected()))
                .toList();
    }

    public List<CommitResponse> listCommits(CurrentUser user, Long projectId, String branch) {
        RepoContext ctx = open(user, projectId);
        return githubApiClient.listCommits(ctx.token(), ctx.owner(), ctx.repo(), branch).stream()
                .map(this::toCommitResponse)
                .toList();
    }

    /* Issues du dépôt, SANS les pull requests */
    public List<IssueResponse> listIssues(CurrentUser user, Long projectId, String state) {
        String safeState = state != null && ISSUE_STATES.contains(state) ? state : "open";
        RepoContext ctx = open(user, projectId);
        return githubApiClient.listIssues(ctx.token(), ctx.owner(), ctx.repo(), safeState).stream()
                .filter(issue -> !issue.isPullRequest())
                .map(this::toIssueResponse)
                .toList();
    }

    /* Crée une issue dans le dépôt lié (réservé aux membres du projet) */
    public IssueResponse createIssue(CurrentUser user, Long projectId, CreateIssueRequest request) {
        if (request == null || request.title() == null || request.title().isBlank()) {
            throw new IntegrationException(HttpStatus.BAD_REQUEST, "Le titre de l'issue est obligatoire");
        }
        RepoContext ctx = open(user, projectId);
        GithubIssue created = githubApiClient.createIssue(
                ctx.token(), ctx.owner(), ctx.repo(), request.title().trim(), request.body());
        return toIssueResponse(created);
    }

    /* Ce dont chaque appel a besoin : un jeton valable + le propriétaire et le nom du dépôt */
    private record RepoContext(String token, String owner, String repo) {
    }

    private RepoContext open(CurrentUser user, Long projectId) {
        projectAccessService.requireMember(user, projectId);              /* 1. membre du projet ? */
        RepositoryLink link = repositoryLinkService.findLink(projectId);  /* 2. un dépôt est lié ? */
        String token = githubAuthService.getValidAccessToken(link.getLinkedByUserId()); /* 3. jeton de celui qui a lié */
        String[] parts = link.getFullName().split("/", 2);               /* "aliiiimc/study" -> aliiiimc + study */
        return new RepoContext(token, parts[0], parts[1]);
    }

    private CommitResponse toCommitResponse(GithubCommit c) {
        GithubCommit.Details details = c.commit();
        String message = details != null && details.message() != null
                ? details.message().split("\n", 2)[0]   /* on garde la 1re ligne, le titre du commit */
                : null;
        GithubCommit.Person gitAuthor = details != null ? details.author() : null;
        return new CommitResponse(
                c.sha(),
                message,
                gitAuthor != null ? gitAuthor.name() : null,
                c.author() != null ? c.author().login() : null,
                gitAuthor != null ? gitAuthor.date() : null,
                c.htmlUrl());
    }

    private IssueResponse toIssueResponse(GithubIssue issue) {
        List<String> labels = issue.labels() == null
                ? List.of()
                : issue.labels().stream().map(GithubIssue.Label::name).toList();
        return new IssueResponse(
                issue.number(),
                issue.title(),
                issue.state(),
                issue.user() != null ? issue.user().login() : null,
                labels,
                issue.comments(),
                issue.htmlUrl(),
                issue.createdAt(),
                issue.updatedAt());
    }

    /* Une issue du dépôt lié, par son numéro : 404 clair si elle n'existe pas, refus si c'est une PR */
    public IssueResponse getIssue(CurrentUser user, Long projectId, Long number) {
        RepoContext ctx = open(user, projectId);
        GithubIssue issue;
        try {
            issue = githubApiClient.getIssue(ctx.token(), ctx.owner(), ctx.repo(), number);
        } catch (HttpClientErrorException.NotFound e) {
            throw new IntegrationException(HttpStatus.NOT_FOUND,
                    "Issue #" + number + " introuvable dans le dépôt lié");
        }
        if (issue.isPullRequest()) {
            throw new IntegrationException(HttpStatus.BAD_REQUEST,
                    "#" + number + " est une pull request, pas une issue");
        }
        return toIssueResponse(issue);
    }
}