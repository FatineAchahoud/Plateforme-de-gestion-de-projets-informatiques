package com.team.integration.service;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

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
    private static final Pattern ISSUE_REFERENCE = Pattern.compile("(?<![\\w/&#-])#(\\d{1,9})\\b");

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
        return githubApiClient.listCommits(ctx.token(), ctx.owner(), ctx.repo(), branch, 30).stream()
                .map(this::toCommitResponse)
                .toList();
    }

    /* Parmi les 100 derniers commits de la branche par défaut, ceux qui citent chacune de ces issues */
    public Map<Long, List<CommitResponse>> findCommitsCiting(CurrentUser user, Long projectId, Set<Long> issueNumbers) {
        RepoContext ctx = open(user, projectId);
        Map<Long, List<CommitResponse>> result = new HashMap<>();
        for (GithubCommit commit : githubApiClient.listCommits(ctx.token(), ctx.owner(), ctx.repo(), null, 100)) {
            /* le message ENTIER : "Fixes #3" est souvent écrit sous le titre */
            for (Long number : citedIssues(commit.commit() != null ? commit.commit().message() : null)) {
                if (issueNumbers.contains(number)) {
                    result.computeIfAbsent(number, n -> new ArrayList<>()).add(toCommitResponse(commit));
                }
            }
        }
        return result;
    }

    /* "Fixes #3 et #12" -> 3 et 12 ; "autre/depot#3" parle d'un autre dépôt : ignoré */
    static Set<Long> citedIssues(String message) {
        Set<Long> numbers = new LinkedHashSet<>();
        Matcher matcher = ISSUE_REFERENCE.matcher(message == null ? "" : message);
        while (matcher.find()) {
            numbers.add(Long.parseLong(matcher.group(1)));
        }
        return numbers;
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

    /* Crée une issue dans le dépôt lié, avec le jeton du membre : elle porte SON nom sur GitHub */
    public IssueResponse createIssue(CurrentUser user, Long projectId, CreateIssueRequest request) {
        if (request == null || request.title() == null || request.title().isBlank()) {
            throw new IntegrationException(HttpStatus.BAD_REQUEST, "Le titre de l'issue est obligatoire");
        }
        RepoContext ctx = openAsMember(user, projectId);
        try {
            return toIssueResponse(githubApiClient.createIssue(
                    ctx.token(), ctx.owner(), ctx.repo(), request.title().trim(), request.body()));
        } catch (HttpClientErrorException.NotFound | HttpClientErrorException.Forbidden e) {
            /* GitHub répond 404 quand le compte ne voit pas le dépôt */
            throw new IntegrationException(HttpStatus.FORBIDDEN, "Ton compte GitHub ne peut pas créer d'issue dans "
                    + ctx.owner() + "/" + ctx.repo() + " : demande l'accès à ce dépôt");
        }
    }

    /* Ce dont chaque appel a besoin : un jeton valable + le propriétaire et le nom du dépôt */
    private record RepoContext(String token, String owner, String repo) {
    }

    private RepoContext open(CurrentUser user, Long projectId) {
        projectAccessService.requireMember(user, projectId);              /* 1. membre du projet ? */
        RepositoryLink link = repositoryLinkService.findLink(projectId);  /* 2. un dépôt est lié ? */
        Long linkedBy = link.getLinkedByUserId();
        if (!linkedBy.equals(user.userId()) && !projectAccessService.isMember(projectId, linkedBy)) {
            /* 3. celui qui a lié a quitté le projet : on ne se sert plus de son jeton */
            throw new IntegrationException(HttpStatus.FORBIDDEN, "La personne qui a lié ce dépôt n'est plus membre "
                    + "du projet : un administrateur doit le délier, puis le lier avec son compte");
        }
        return context(link, githubAuthService.getValidAccessToken(linkedBy));   /* 4. jeton de celui qui a lié */
    }

    /* Comme open, mais avec le jeton de l'utilisateur lui-même : pour écrire sur GitHub en son nom */
    private RepoContext openAsMember(CurrentUser user, Long projectId) {
        projectAccessService.requireMember(user, projectId);
        RepositoryLink link = repositoryLinkService.findLink(projectId);
        try {
            return context(link, githubAuthService.getValidAccessToken(user.userId()));
        } catch (IntegrationException e) {   /* pas de compte GitHub, ou connexion expirée */
            throw new IntegrationException(HttpStatus.FORBIDDEN,
                    "Connecte ton compte GitHub sur cette page : l'issue sera créée à ton nom");
        }
    }

    private RepoContext context(RepositoryLink link, String token) {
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