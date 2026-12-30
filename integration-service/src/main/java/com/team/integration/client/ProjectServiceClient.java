package com.team.integration.client;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import com.team.integration.dto.MemberAccessResponse;
import com.team.integration.dto.ProjectAccessResponse;
import com.team.integration.exception.IntegrationException;
import com.team.integration.security.CurrentUser;

@Component
public class ProjectServiceClient {

    private final RestClient restClient;

    public ProjectServiceClient(@Value("${project-service.url}") String baseUrl) {
        this.restClient = RestClient.builder().baseUrl(baseUrl).build();
    }

    /* Cette personne est-elle membre du projet ? Route interne, réservée aux services (la gateway la bloque) */
    public boolean isMember(Long projectId, Long userId) {
        MemberAccessResponse access;
        try {
            access = restClient.get()
                    .uri("/api/internal/projects/{projectId}/members/{userId}/access", projectId, userId)
                    .retrieve()
                    .body(MemberAccessResponse.class);
        } catch (RestClientException e) {   /* sans réponse sûre, on refuse */
            throw new IntegrationException(HttpStatus.BAD_GATEWAY,
                    "project-service ne répond pas correctement : impossible de vérifier les membres du projet");
        }
        return access != null && access.member();
    }

    /* Demande le projet à project-service en se présentant comme l'utilisateur courant */
    public ProjectAccessResponse getProject(CurrentUser user, Long projectId) {
        try {
            return restClient.get()
                    .uri("/api/projects/{id}", projectId)
                    .headers(headers -> {
                        if (user.authorization() != null) {
                            headers.set(HttpHeaders.AUTHORIZATION, user.authorization());   /* on transmet son JWT */
                        } else {
                            headers.set("X-User-Id", String.valueOf(user.userId()));
                        }
                    })
                    .retrieve()
                    .body(ProjectAccessResponse.class);
        } catch (HttpClientErrorException e) {
            int code = e.getStatusCode().value();
            if (code == 404) {
                throw new IntegrationException(HttpStatus.NOT_FOUND, "Projet introuvable");
            }
            if (code == 403) {
                throw new IntegrationException(HttpStatus.FORBIDDEN, "Tu n'es pas membre de ce projet");
            }
            throw new IntegrationException(HttpStatus.UNAUTHORIZED, "project-service a refusé l'identité de l'utilisateur");
        } catch (ResourceAccessException e) {
            throw new IntegrationException(HttpStatus.BAD_GATEWAY, "project-service est injoignable");
        }
    }
}