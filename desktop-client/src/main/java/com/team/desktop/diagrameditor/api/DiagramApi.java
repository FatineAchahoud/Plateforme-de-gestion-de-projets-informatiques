package com.team.desktop.diagrameditor.api;

import java.util.ArrayList;
import java.util.List;

import com.team.desktop.diagrameditor.api.DiagramModels.CreateRequest;
import com.team.desktop.diagrameditor.api.DiagramModels.DiagramDetails;
import com.team.desktop.diagrameditor.api.DiagramModels.DiagramSummary;
import com.team.desktop.diagrameditor.api.DiagramModels.Project;
import com.team.desktop.diagrameditor.api.DiagramModels.ProjectPage;
import com.team.desktop.diagrameditor.api.DiagramModels.UpdateRequest;
import com.team.desktop.diagrameditor.model.DiagramKind;
import com.team.desktop.github.ApiException;
import com.team.desktop.github.IntegrationApi;

public class DiagramApi {

    private final IntegrationApi projectApi;
    private final IntegrationApi diagramApi;

    public DiagramApi(IntegrationApi projectApi, IntegrationApi diagramApi) {
        this.projectApi = projectApi;
        this.diagramApi = diagramApi;
    }

    public List<Project> projects() throws ApiException {
        ProjectPage page = projectApi.get("/api/projects?size=100", ProjectPage.class);
        return page == null || page.items() == null ? List.of() : page.items();
    }

    public List<Project> adminProjects() throws ApiException {
        List<Project> projects = new ArrayList<>();
        int pageNumber = 0;
        ProjectPage page;
        do {
            page = projectApi.get("/api/projects?role=ADMIN&size=100&page=" + pageNumber,
                    ProjectPage.class);
            if (page == null) {
                break;
            }
            if (page.items() != null) {
                projects.addAll(page.items());
            }
            pageNumber++;
        } while (page.hasNext());
        return projects;
    }

    public List<DiagramSummary> mine() throws ApiException {
        DiagramSummary[] diagrams = diagramApi.get("/api/diagrams/mine", DiagramSummary[].class);
        return diagrams == null ? List.of() : List.of(diagrams);
    }

    public List<DiagramSummary> inProject(Long projectId) throws ApiException {
        DiagramSummary[] diagrams = diagramApi.get("/api/projects/" + projectId + "/diagrams",
                DiagramSummary[].class);
        return diagrams == null ? List.of() : List.of(diagrams);
    }

    public DiagramDetails get(Long id) throws ApiException {
        return diagramApi.get("/api/diagrams/" + id, DiagramDetails.class);
    }

    public DiagramDetails create(Long projectId, String name, DiagramKind kind, String content) throws ApiException {
        return diagramApi.post("/api/projects/" + projectId + "/diagrams",
                new CreateRequest(name, kind.name(), content), DiagramDetails.class);
    }

    public DiagramDetails update(Long id, String name, String content, Long version) throws ApiException {
        return diagramApi.put("/api/diagrams/" + id, new UpdateRequest(name, content, version), DiagramDetails.class);
    }

    public DiagramDetails approve(Long id, Long version) throws ApiException {
        return diagramApi.post("/api/diagrams/" + id + "/approve?version=" + version,
                null, DiagramDetails.class);
    }

    public DiagramDetails reject(Long id, Long version, String reason) throws ApiException {
        return diagramApi.post("/api/diagrams/" + id + "/reject?version=" + version,
                new RejectRequest(reason), DiagramDetails.class);
    }

    private record RejectRequest(String reason) {
    }
}
