package com.team.dashboard.client;

import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpStatusCodeException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.team.dashboard.dto.TaskInfo;
import com.team.dashboard.exception.ServiceUnavailableException;
import com.team.dashboard.security.CurrentUser;

/*
 * task-service (Nada) : les tâches d'un projet.
 * Contrat attendu : GET {url}{tasks-path}?projectId={id} -> tableau de TaskResponse.
 * Adresse et chemin sont configurables (TASK_SERVICE_URL, TASK_SERVICE_TASKS_PATH) car task-service n'a pas encore de contrôleur.
 * Accepte aussi une page {"content": [...]} ou {"items": [...]}, au cas où l'endpoint final serait paginé.
 * En cas d'échec : ServiceUnavailableException -> le tableau de bord affiche tasksAvailable: false.
 */
@Component
public class TaskClient {

    private final RestClient restClient;
    private final String tasksPath;
    private final ObjectMapper objectMapper;

    public TaskClient(@Value("${dashboard.task-service.url}") String baseUrl,
                      @Value("${dashboard.task-service.tasks-path:/api/tasks}") String tasksPath,
                      ObjectMapper objectMapper) {
        this.restClient = ClientSupport.restClient(baseUrl);
        this.tasksPath = tasksPath;
        this.objectMapper = objectMapper;
    }

    public List<TaskInfo> getTasks(CurrentUser user, Long projectId) {
        JsonNode body;
        try {
            body = restClient.get()
                    .uri(tasksPath + "?projectId={projectId}", projectId)
                    .headers(headers -> ClientSupport.identify(headers, user))
                    .retrieve()
                    .body(JsonNode.class);
        } catch (HttpStatusCodeException e) {
            throw new ServiceUnavailableException("task-service a répondu " + e.getStatusCode().value()
                    + " sur " + tasksPath + " : statistiques de tâches indisponibles");
        } catch (RestClientException e) {
            throw new ServiceUnavailableException("task-service est injoignable : statistiques de tâches indisponibles");
        }

        JsonNode array = body;
        if (body != null && body.isObject()) {
            array = body.has("content") ? body.get("content") : body.get("items");
        }
        if (array == null || !array.isArray()) {
            throw new ServiceUnavailableException("Réponse de task-service dans un format inattendu");
        }
        try {
            TaskInfo[] tasks = objectMapper.treeToValue(array, TaskInfo[].class);
            /* Par prudence : on ne garde que les tâches de ce projet */
            return List.of(tasks).stream()
                    .filter(task -> task.projectId() == null || task.projectId().equals(projectId))
                    .toList();
        } catch (Exception e) {
            throw new ServiceUnavailableException("Réponse de task-service illisible");
        }
    }
}
