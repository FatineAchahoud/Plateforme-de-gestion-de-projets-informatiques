package com.team.desktop.github;

import java.util.List;
import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonProperty;

/* Les réponses JSON des services, côté client (mêmes noms de champs que les DTO des serveurs) */
public final class GithubModels {

    private GithubModels() {
    }

    /* ---------- integration-service : compte GitHub ---------- */

    /* GET /api/integration/github/status */
    public record Status(boolean connected, String githubLogin, String reconnectBefore) {
    }

    /* POST /api/integration/github/device/start */
    public record DeviceStart(String userCode, String verificationUri, int expiresIn, int interval) {
    }

    /* POST /api/integration/github/device/poll : PENDING, SLOW_DOWN, AUTHORIZED, DENIED ou EXPIRED */
    public record DevicePoll(String status) {
    }

    /* ---------- integration-service : dépôts et liaison projet <-> dépôt ---------- */

    /* GET /api/integration/github/repositories (le serveur garde les noms de GitHub : full_name, private...) */
    public record Repository(
            Long id,
            String name,
            @JsonProperty("full_name") String fullName,
            @JsonProperty("private") boolean isPrivate,
            @JsonProperty("html_url") String htmlUrl,
            @JsonProperty("default_branch") String defaultBranch,
            String description) {
    }

    /* GET / POST /api/integration/repository-links */
    public record RepositoryLink(
            Long projectId,
            Long githubRepoId,
            String fullName,
            String htmlUrl,
            Long linkedByUserId,
            String linkedAt) {
    }

    /* Corps de POST /api/integration/repository-links */
    public record LinkRequest(Long projectId, Long githubRepoId) {
    }
    /* ---------- integration-service : activité du dépôt lié à un projet ---------- */

    /* GET /api/integration/projects/{id}/github/branches */
    public record Branch(
            String name,
            String lastCommitSha,
            @JsonProperty("isProtected") @JsonAlias("protected") boolean isProtected) {
    }

    /* GET .../github/commits?branch=... */
    public record Commit(
            String sha,
            String message,
            String authorName,
            String authorLogin,
            String date,
            String htmlUrl) {
    }

    /* GET et POST .../github/issues */
    public record Issue(
            Long number,
            String title,
            String state,
            String authorLogin,
            List<String> labels,
            int comments,
            String htmlUrl,
            String createdAt,
            String updatedAt) {
    }

    /* Corps de POST .../github/issues */
    public record NewIssue(String title, String body) {
    }

    /* ---------- integration-service : lien tâche <-> issue ---------- */

    /* GET .../tasks/{taskId}/issue, POST et PUT idem, GET .../task-issues (liste ; issueState y est null) */
    public record TaskIssueLink(
            Long taskId,
            Long projectId,
            Long issueNumber,
            String issueTitle,
            String issueState,
            String htmlUrl,
            Long linkedByUserId,
            String linkedAt) {
    }

    /* Corps de PUT .../tasks/{taskId}/issue : lier une issue qui existe déjà */
    public record LinkIssueRequest(Long issueNumber) {
    }

    /* ---------- project-service (partie de Rabie), lu en lecture seule ---------- */

    /* GET /api/projects : une page de projets dont l'utilisateur est membre */
    public record ProjectPage(List<Project> items) {
    }

    /* currentUserRole : ADMIN ou USER dans ce projet */
    public record Project(Long id, String name, String status, String currentUserRole) {

        public boolean isAdmin() {
            return "ADMIN".equals(currentUserRole);
        }
    }
}
