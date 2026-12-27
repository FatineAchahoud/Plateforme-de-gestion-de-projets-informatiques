package com.team.integration.client;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;

import com.team.integration.dto.GithubBranch;
import com.team.integration.dto.GithubCommit;
import com.team.integration.dto.GithubInstallationsResponse;
import com.team.integration.dto.GithubIssue;
import com.team.integration.dto.GithubRepositoriesResponse;
import com.team.integration.dto.GithubUserResponse;

@Component
public class GithubApiClient {

    private final RestClient restClient;

    public GithubApiClient() {
        this.restClient = RestClient.builder()
                .baseUrl("https://api.github.com")
                .defaultHeader("Accept", "application/vnd.github+json")
                .defaultHeader("X-GitHub-Api-Version", "2026-03-10")
                .defaultHeader("User-Agent", "integration-service")
                .build();
    }

    public GithubUserResponse getAuthenticatedUser(String accessToken) {
        return restClient.get()
                .uri("/user")
                .header("Authorization", "Bearer " + accessToken)
                .retrieve()
                .body(GithubUserResponse.class);
    }

    public GithubInstallationsResponse getInstallations(String accessToken) {
        return restClient.get()
                .uri("/user/installations?per_page=100")
                .header("Authorization", "Bearer " + accessToken)
                .retrieve()
                .body(GithubInstallationsResponse.class);
    }

    public GithubRepositoriesResponse getInstallationRepositories(String accessToken, Long installationId) {
        return restClient.get()
                .uri("/user/installations/{id}/repositories?per_page=100", installationId)
                .header("Authorization", "Bearer " + accessToken)
                .retrieve()
                .body(GithubRepositoriesResponse.class);
    }

    /* Les branches d'un dépôt (100 max) */
    public List<GithubBranch> listBranches(String accessToken, String owner, String repo) {
        GithubBranch[] branches = restClient.get()
                .uri("/repos/{owner}/{repo}/branches?per_page=100", owner, repo)
                .header("Authorization", "Bearer " + accessToken)
                .retrieve()
                .body(GithubBranch[].class);
        return branches == null ? List.of() : List.of(branches);
    }

    /* Les derniers commits (100 max), sur une branche donnée ou sur la branche par défaut */
    public List<GithubCommit> listCommits(String accessToken, String owner, String repo, String branch, int count) {
        GithubCommit[] commits;
        try {
            commits = restClient.get()
                    .uri(builder -> builder.path("/repos/{owner}/{repo}/commits")
                            .queryParam("per_page", count)
                            .queryParamIfPresent("sha", Optional.ofNullable(branch))
                            .build(owner, repo))
                    .header("Authorization", "Bearer " + accessToken)
                    .retrieve()
                    .body(GithubCommit[].class);
        } catch (HttpClientErrorException.Conflict e) {
            return List.of();   /* 409 : le dépôt est vide, il n'a encore aucun commit */
        }
        return commits == null ? List.of() : List.of(commits);
    }

    /* Les issues (PR comprises : à filtrer ensuite), state = open, closed ou all */
    public List<GithubIssue> listIssues(String accessToken, String owner, String repo, String state) {
        GithubIssue[] issues = restClient.get()
                .uri("/repos/{owner}/{repo}/issues?state={state}&per_page=50", owner, repo, state)
                .header("Authorization", "Bearer " + accessToken)
                .retrieve()
                .body(GithubIssue[].class);
        return issues == null ? List.of() : List.of(issues);
    }

    /* Crée une issue : GitHub attend du JSON {"title": ..., "body": ...} */
    public GithubIssue createIssue(String accessToken, String owner, String repo, String title, String body) {
        Map<String, Object> payload = new HashMap<>();
        payload.put("title", title);
        if (body != null && !body.isBlank()) {
            payload.put("body", body);
        }
        return restClient.post()
                .uri("/repos/{owner}/{repo}/issues", owner, repo)
                .header("Authorization", "Bearer " + accessToken)
                .contentType(MediaType.APPLICATION_JSON)
                .body(payload)
                .retrieve()
                .body(GithubIssue.class);
    }

    /* Une issue précise, par son numéro (#n) */
    public GithubIssue getIssue(String accessToken, String owner, String repo, Long number) {
        return restClient.get()
                .uri("/repos/{owner}/{repo}/issues/{number}", owner, repo, number)
                .header("Authorization", "Bearer " + accessToken)
                .retrieve()
                .body(GithubIssue.class);
    }
}