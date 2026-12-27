package com.team.desktop.task;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.team.desktop.github.ApiException;
import com.team.desktop.github.IntegrationApi;
import com.team.desktop.task.TaskModels.Board;
import com.team.desktop.task.TaskModels.HistoryItem;
import com.team.desktop.task.TaskModels.ProjectPageDto;
import com.team.desktop.task.TaskModels.ProjectRef;
import com.team.desktop.task.TaskModels.TaskItem;
import com.team.desktop.task.TaskModels.TaskStatus;

/* Appels vers task-service (et la liste des projets de l'utilisateur) via le gateway.
   L'identité de l'utilisateur vient du JWT : rien à envoyer à la main. */
public class TaskApiClient {

    private final IntegrationApi api;

    public TaskApiClient(IntegrationApi api) {
        this.api = api;
    }

    public List<ProjectRef> listMyProjects() throws ApiException {
        ProjectPageDto page = api.get("/api/projects?page=0&size=100&sortBy=name&direction=asc",
                ProjectPageDto.class);
        return page == null || page.items() == null ? List.of() : page.items();
    }

    public Board getBoard(long projectId) throws ApiException {
        return api.get("/api/tasks/board?projectId=" + projectId, Board.class);
    }

    public TaskItem create(Map<String, Object> body) throws ApiException {
        return api.post("/api/tasks", body, TaskItem.class);
    }

    public TaskItem update(long id, Map<String, Object> body) throws ApiException {
        return api.put("/api/tasks/" + id, body, TaskItem.class);
    }

    public TaskItem changeStatus(long id, TaskStatus status) throws ApiException {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("status", status.name());
        return api.patch("/api/tasks/" + id + "/status", body, TaskItem.class);
    }

    /* assigneeId == null : la tâche n'est plus affectée */
    public TaskItem assign(long id, Long assigneeId) throws ApiException {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("assigneeId", assigneeId);
        return api.patch("/api/tasks/" + id + "/assignee", body, TaskItem.class);
    }

    public TaskItem selfAssign(long id) throws ApiException {
        return api.post("/api/tasks/" + id + "/self-assign", null, TaskItem.class);
    }

    public void delete(long id) throws ApiException {
        api.delete("/api/tasks/" + id);
    }

    public List<HistoryItem> history(long id) throws ApiException {
        HistoryItem[] items = api.get("/api/tasks/" + id + "/history", HistoryItem[].class);
        return items == null ? List.of() : List.of(items);
    }
}