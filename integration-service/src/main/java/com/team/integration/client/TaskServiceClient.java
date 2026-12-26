package com.team.integration.client;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;

import com.team.integration.dto.TaskInfoResponse;
import com.team.integration.exception.IntegrationException;
import com.team.integration.security.CurrentUser;

/* task-service (partie de Nada), en lecture seule : la tâche existe-t-elle, et dans CE projet ? */
@Component
public class TaskServiceClient {

    private static final Logger log = LoggerFactory.getLogger(TaskServiceClient.class);

    private final RestClient restClient;

    public TaskServiceClient(@Value("${task-service.url}") String baseUrl) {
        this.restClient = RestClient.builder().baseUrl(baseUrl).build();
    }

    public void requireTaskInProject(CurrentUser user, Long projectId, Long taskId) {
        TaskInfoResponse task;
        try {
            task = restClient.get()
                    .uri("/api/tasks/{id}", taskId)
                    .headers(headers -> {
                        if (user.authorization() != null) {
                            headers.set(HttpHeaders.AUTHORIZATION, user.authorization());
                        }
                        headers.set("X-User-Id", String.valueOf(user.userId()));
                    })
                    .retrieve()
                    .body(TaskInfoResponse.class);
        } catch (HttpClientErrorException.NotFound e) {
            throw new IntegrationException(HttpStatus.NOT_FOUND, "La tâche " + taskId + " n'existe pas");
        } catch (ResourceAccessException e) {
            /* TEMPORAIRE : task-service n'est pas encore sur main, on accepte la liaison sans vérifier.
               Quand il fera partie du projet, répondre 502 ici comme ProjectServiceClient. */
            log.warn("task-service est injoignable : tâche {} liée sans vérification", taskId);
            return;
        }
        if (task == null || !projectId.equals(task.projectId())) {
            throw new IntegrationException(HttpStatus.NOT_FOUND,
                    "La tâche " + taskId + " n'appartient pas à ce projet");
        }
    }
}
