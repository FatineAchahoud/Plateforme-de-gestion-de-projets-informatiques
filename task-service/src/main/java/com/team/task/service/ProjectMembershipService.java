package com.team.task.service;

import com.team.task.exception.ApiException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;

@Service
public class ProjectMembershipService {

    private final RestClient restClient;

    public ProjectMembershipService(@Value("${project-service.url}") String baseUrl) {
        this.restClient = RestClient.builder().baseUrl(baseUrl).build();
    }

    /** Vérifie que l'utilisateur est membre du projet : project-service répond 403 ou 404 sinon. */
    public void assertMember(Long projectId, Long userId) {
        try {
            restClient.get()
                    .uri("/api/projects/{id}", projectId)
                    .header("X-User-Id", String.valueOf(userId))
                    .retrieve()
                    .toBodilessEntity();
        } catch (HttpClientErrorException e) {
            int code = e.getStatusCode().value();
            if (code == 404) {
                throw new ApiException(HttpStatus.NOT_FOUND, "Projet introuvable");
            }
            if (code == 403) {
                throw new ApiException(HttpStatus.FORBIDDEN, "Vous n'êtes pas membre de ce projet");
            }
            throw new ApiException(HttpStatus.UNAUTHORIZED,
                    "project-service a refusé l'identité de l'utilisateur");
        } catch (ResourceAccessException e) {
            throw new ApiException(HttpStatus.BAD_GATEWAY, "project-service est injoignable");
        }
    }
}
