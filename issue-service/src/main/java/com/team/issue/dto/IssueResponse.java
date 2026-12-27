package com.team.issue.dto;

import java.time.LocalDateTime;

import com.team.issue.entity.Issue;
import com.team.issue.entity.IssueCategory;
import com.team.issue.entity.IssuePriority;
import com.team.issue.entity.IssueStatus;
import com.team.issue.service.IssuePermissions;

/*
 * Un problème tel que le client le reçoit.
 * Les champs can... disent ce que l'utilisateur courant a le droit de faire : l'écran JavaFX s'en sert
 * pour afficher ou cacher ses boutons, mais le serveur revérifie à chaque requête.
 */
public record IssueResponse(
        Long id,
        Long projectId,
        Long reporterId,
        Long assigneeId,
        String title,
        String description,
        IssueCategory category,
        IssuePriority priority,
        IssueStatus status,
        LocalDateTime createdAt,
        LocalDateTime updatedAt,
        LocalDateTime resolvedAt,
        boolean canEdit,
        boolean canChangePriority,
        boolean canAssign,
        boolean canChangeStatus,
        boolean canDelete) {

    public static IssueResponse from(Issue issue, String projectRole, Long currentUserId) {
        IssuePermissions rights = new IssuePermissions(projectRole, currentUserId,
                issue.getReporterId(), issue.getAssigneeId(), issue.getStatus());
        return new IssueResponse(
                issue.getId(),
                issue.getProjectId(),
                issue.getReporterId(),
                issue.getAssigneeId(),
                issue.getTitle(),
                issue.getDescription(),
                issue.getCategory(),
                issue.getPriority(),
                issue.getStatus(),
                issue.getCreatedAt(),
                issue.getUpdatedAt(),
                issue.getResolvedAt(),
                rights.canEdit(),
                rights.canChangePriority(),
                rights.canAssign(),
                rights.canChangeStatus(),
                rights.canDelete());
    }
}
