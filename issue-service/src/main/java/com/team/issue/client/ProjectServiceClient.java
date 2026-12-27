package com.team.issue.client;

import java.time.Duration;
import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;

import com.team.issue.dto.ProjectAccess;
import com.team.issue.dto.ProjectMember;
import com.team.issue.exception.IssueException;
import com.team.issue.security.CurrentUser;

/*
 * Appels REST vers project-service (Rabie), au nom de l'utilisateur courant.
 * Si project-service ne répond pas, on renvoie 502 : on ne laisse JAMAIS passer une opération non vérifiée.
 */
@Component
public class ProjectServiceClient {

    private final RestClient restClient;

    public ProjectServiceClient(@Value("${project-service.url}") String baseUrl) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(3));
        factory.setReadTimeout(Duration.ofSeconds(5));
        this.restClient = RestClient.builder().baseUrl(baseUrl).requestFactory(factory).build();
    }

    /* GET /api/projects/{id} : 403 si l'utilisateur n'est pas membre ; currentUserRole = ADMIN ou USER */
    public ProjectAccess getProject(CurrentUser user, Long projectId) {
        try {
            ProjectAccess project = restClient.get()
                    .uri("/api/projects/{id}", projectId)
                    .headers(headers -> identify(headers, user))
                    .retrieve()
                    .body(ProjectAccess.class);
            if (project == null || project.currentUserRole() == null) {
                throw new IssueException(HttpStatus.FORBIDDEN, "Tu n'es pas membre de ce projet");
            }
            return project;
        } catch (HttpClientErrorException e) {
            throw translate(e);
        } catch (HttpServerErrorException | ResourceAccessException e) {
            throw unavailable();
        }
    }

    /* GET /api/projects/{id}/members : pour vérifier qu'un futur assigné est bien membre */
    public List<ProjectMember> getMembers(CurrentUser user, Long projectId) {
        try {
            ProjectMember[] members = restClient.get()
                    .uri("/api/projects/{id}/members", projectId)
                    .headers(headers -> identify(headers, user))
                    .retrieve()
                    .body(ProjectMember[].class);
            return members == null ? List.of() : List.of(members);
        } catch (HttpClientErrorException e) {
            throw translate(e);
        } catch (HttpServerErrorException | ResourceAccessException e) {
            throw unavailable();
        }
    }

    /* On transmet le JWT de l'utilisateur, ou son X-User-Id */
    private void identify(HttpHeaders headers, CurrentUser user) {
        if (user.authorization() != null) {
            headers.set(HttpHeaders.AUTHORIZATION, user.authorization());
        } else {
            headers.set("X-User-Id", String.valueOf(user.userId()));
        }
    }

    private IssueException translate(HttpClientErrorException e) {
        int code = e.getStatusCode().value();
        if (code == 404) {
            return new IssueException(HttpStatus.NOT_FOUND, "Projet introuvable");
        }
        if (code == 403) {
            return new IssueException(HttpStatus.FORBIDDEN, "Tu n'es pas membre de ce projet");
        }
        if (code == 401) {
            return new IssueException(HttpStatus.UNAUTHORIZED, "project-service a refusé l'identité de l'utilisateur");
        }
        return new IssueException(HttpStatus.BAD_GATEWAY, "Réponse inattendue de project-service (" + code + ")");
    }

    private IssueException unavailable() {
        return new IssueException(HttpStatus.BAD_GATEWAY,
                "project-service est injoignable : impossible de vérifier les droits sur le projet");
    }
}
