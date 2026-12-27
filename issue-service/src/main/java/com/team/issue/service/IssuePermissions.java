package com.team.issue.service;

import com.team.issue.entity.IssueStatus;

/*
 * Les règles de droits sur UN problème, pour UN utilisateur, dans UN projet.
 * Le rôle (ADMIN ou USER) est celui du projet, donné par project-service : il change d'un projet à l'autre.
 * Classe sans Spring : facile à lire et à tester.
 */
public class IssuePermissions {

    private final boolean admin;
    private final Long userId;
    private final Long reporterId;
    private final Long assigneeId;
    private final IssueStatus status;

    public IssuePermissions(String projectRole, Long userId, Long reporterId, Long assigneeId, IssueStatus status) {
        this.admin = "ADMIN".equals(projectRole);
        this.userId = userId;
        this.reporterId = reporterId;
        this.assigneeId = assigneeId;
        this.status = status;
    }

    public boolean isAdmin() {
        return admin;
    }

    public boolean isReporter() {
        return userId != null && userId.equals(reporterId);
    }

    public boolean isAssignee() {
        return userId != null && userId.equals(assigneeId);
    }

    /* Modifier titre, description, catégorie : l'ADMIN ou celui qui a déclaré le problème */
    public boolean canEdit() {
        return admin || isReporter();
    }

    /* Changer la priorité : ADMIN seulement */
    public boolean canChangePriority() {
        return admin;
    }

    /* Assigner (ou désassigner) : ADMIN seulement */
    public boolean canAssign() {
        return admin;
    }

    /* Changer le statut : l'ADMIN ou le membre assigné */
    public boolean canChangeStatus() {
        return admin || isAssignee();
    }

    /* Supprimer : l'ADMIN, ou le déclarant tant que le problème est encore OPEN */
    public boolean canDelete() {
        return admin || (isReporter() && status == IssueStatus.OPEN);
    }
}
