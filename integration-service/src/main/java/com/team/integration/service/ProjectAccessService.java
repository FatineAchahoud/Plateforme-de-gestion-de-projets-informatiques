package com.team.integration.service;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import com.team.integration.client.ProjectServiceClient;
import com.team.integration.dto.ProjectAccessResponse;
import com.team.integration.exception.IntegrationException;
import com.team.integration.security.CurrentUser;

@Service
public class ProjectAccessService {

    private final ProjectServiceClient projectServiceClient;

    public ProjectAccessService(ProjectServiceClient projectServiceClient) {
        this.projectServiceClient = projectServiceClient;
    }

    /* Membre du projet (ADMIN ou USER) : project-service lève déjà 403/404 sinon */
    public void requireMember(CurrentUser user, Long projectId) {
        projectServiceClient.getProject(user, projectId);
    }

    /* Quelqu'un d'autre que l'utilisateur courant est-il (encore) membre du projet ? */
    public boolean isMember(Long projectId, Long userId) {
        return projectServiceClient.isMember(projectId, userId);
    }

    /* Administrateur du projet */
    public void requireAdmin(CurrentUser user, Long projectId) {
        ProjectAccessResponse project = projectServiceClient.getProject(user, projectId);
        if (!"ADMIN".equals(project.currentUserRole())) {
            throw new IntegrationException(HttpStatus.FORBIDDEN,
                    "Seul un administrateur du projet peut faire cela");
        }
    }
}