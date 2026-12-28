package com.team.diagram.client;

import java.time.Duration;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;

import com.team.diagram.dto.ProjectAccess;
import com.team.diagram.exception.DiagramException;
import com.team.diagram.security.CurrentUser;

@Component
public class ProjectServiceClient {

    private final RestClient restClient;

    public ProjectServiceClient(@Value("${project-service.url}") String baseUrl) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(3));
        factory.setReadTimeout(Duration.ofSeconds(5));
        this.restClient = RestClient.builder().baseUrl(baseUrl).requestFactory(factory).build();
    }

    public ProjectAccess getProject(CurrentUser user, Long projectId) {
        try {
            ProjectAccess project = restClient.get()
                    .uri("/api/projects/{id}", projectId)
                    .headers(headers -> identify(headers, user))
                    .retrieve()
                    .body(ProjectAccess.class);
            if (project == null || project.currentUserRole() == null) {
                throw new DiagramException(HttpStatus.FORBIDDEN, "Tu n'es pas membre de ce projet");
            }
            return project;
        } catch (HttpClientErrorException e) {
            throw translate(e);
        } catch (HttpServerErrorException | ResourceAccessException e) {
            throw new DiagramException(HttpStatus.BAD_GATEWAY,
                    "project-service est injoignable : impossible de vérifier les droits sur le projet");
        }
    }

    private void identify(HttpHeaders headers, CurrentUser user) {
        if (user.authorization() != null) {
            headers.set(HttpHeaders.AUTHORIZATION, user.authorization());
        } else {
            headers.set("X-User-Id", String.valueOf(user.userId()));
        }
    }

    private DiagramException translate(HttpClientErrorException e) {
        int code = e.getStatusCode().value();
        if (code == 404) {
            return new DiagramException(HttpStatus.NOT_FOUND, "Projet introuvable");
        }
        if (code == 403) {
            return new DiagramException(HttpStatus.FORBIDDEN, "Tu n'es pas membre de ce projet");
        }
        if (code == 401) {
            return new DiagramException(HttpStatus.UNAUTHORIZED, "project-service a refusé l'identité de l'utilisateur");
        }
        return new DiagramException(HttpStatus.BAD_GATEWAY, "Réponse inattendue de project-service (" + code + ")");
    }
}
