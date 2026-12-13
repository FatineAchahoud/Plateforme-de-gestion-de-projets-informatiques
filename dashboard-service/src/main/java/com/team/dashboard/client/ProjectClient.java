package com.team.dashboard.client;

import java.util.ArrayList;
import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import com.team.dashboard.dto.MemberInfo;
import com.team.dashboard.dto.ProjectInfo;
import com.team.dashboard.dto.ProjectPage;
import com.team.dashboard.exception.DashboardException;
import com.team.dashboard.security.CurrentUser;

/*
 * project-service (Rabie) : projets, rôle de l'utilisateur et membres.
 * Sans lui on ne peut pas vérifier les droits : s'il ne répond pas, on renvoie 502 (aucun chiffre non vérifié).
 */
@Component
public class ProjectClient {

    private static final int PAGE_SIZE = 100;   /* maximum accepté par project-service */
    private static final int MAX_PAGES = 20;

    private final RestClient restClient;

    public ProjectClient(@Value("${dashboard.project-service.url}") String baseUrl) {
        this.restClient = ClientSupport.restClient(baseUrl);
    }

    /* GET /api/projects : tous les projets dont l'utilisateur est membre (on lit les pages tant que hasNext) */
    public List<ProjectInfo> getMyProjects(CurrentUser user) {
        List<ProjectInfo> projects = new ArrayList<>();
        for (int page = 0; page < MAX_PAGES; page++) {
            int pageNumber = page;   /* une lambda ne peut utiliser que des variables qui ne changent plus */
            ProjectPage result = call(() -> restClient.get()
                    .uri("/api/projects?page={page}&size={size}", pageNumber, PAGE_SIZE)
                    .headers(headers -> ClientSupport.identify(headers, user))
                    .retrieve()
                    .body(ProjectPage.class));
            if (result == null || result.items() == null) {
                break;
            }
            projects.addAll(result.items());
            if (!result.hasNext()) {
                break;
            }
        }
        return projects;
    }

    /* GET /api/projects/{id} : 403 si pas membre ; currentUserRole = ADMIN ou USER dans CE projet */
    public ProjectInfo getProject(CurrentUser user, Long projectId) {
        ProjectInfo project = call(() -> restClient.get()
                .uri("/api/projects/{id}", projectId)
                .headers(headers -> ClientSupport.identify(headers, user))
                .retrieve()
                .body(ProjectInfo.class));
        if (project == null || project.currentUserRole() == null) {
            throw new DashboardException(HttpStatus.FORBIDDEN, "Tu n'es pas membre de ce projet");
        }
        return project;
    }

    /* GET /api/projects/{id}/members */
    public List<MemberInfo> getMembers(CurrentUser user, Long projectId) {
        MemberInfo[] members = call(() -> restClient.get()
                .uri("/api/projects/{id}/members", projectId)
                .headers(headers -> ClientSupport.identify(headers, user))
                .retrieve()
                .body(MemberInfo[].class));
        return members == null ? List.of() : List.of(members);
    }

    private interface Call<T> {
        T run();
    }

    private <T> T call(Call<T> call) {
        try {
            return call.run();
        } catch (HttpClientErrorException e) {
            int code = e.getStatusCode().value();
            if (code == 404) {
                throw new DashboardException(HttpStatus.NOT_FOUND, "Projet introuvable");
            }
            if (code == 403) {
                throw new DashboardException(HttpStatus.FORBIDDEN, "Tu n'es pas membre de ce projet");
            }
            if (code == 401) {
                throw new DashboardException(HttpStatus.UNAUTHORIZED, "project-service a refusé l'identité de l'utilisateur");
            }
            throw new DashboardException(HttpStatus.BAD_GATEWAY, "Réponse inattendue de project-service (" + code + ")");
        } catch (RestClientException e) {   /* injoignable, erreur 5xx, JSON illisible */
            throw new DashboardException(HttpStatus.BAD_GATEWAY,
                    "project-service est injoignable : impossible de vérifier tes projets");
        }
    }
}
