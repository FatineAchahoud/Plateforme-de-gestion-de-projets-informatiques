package com.team.diagram.dto;

import java.time.Instant;

import com.team.diagram.entity.Diagram;
import com.team.diagram.entity.DiagramKind;
import com.team.diagram.entity.DiagramStatus;
import com.team.diagram.service.DiagramPermissions;

public record DiagramResponse(
        Long id,
        Long projectId,
        String name,
        DiagramKind kind,
        DiagramStatus status,
        String content,
        Long authorId,
        Long lastEditorId,
        Long reviewerId,
        String rejectionReason,
        Instant createdAt,
        Instant updatedAt,
        Instant submittedAt,
        Instant reviewedAt,
        Long version,
        String currentUserRole,
        boolean canEdit,
        boolean canSubmit,
        boolean canReview,
        boolean canReopen,
        boolean canDelete) {

    public static DiagramResponse from(Diagram diagram, DiagramPermissions permissions) {
        return new DiagramResponse(
                diagram.getId(),
                diagram.getProjectId(),
                diagram.getName(),
                diagram.getKind(),
                diagram.getStatus(),
                diagram.getContent(),
                diagram.getAuthorId(),
                diagram.getLastEditorId(),
                diagram.getReviewerId(),
                diagram.getRejectionReason(),
                diagram.getCreatedAt(),
                diagram.getUpdatedAt(),
                diagram.getSubmittedAt(),
                diagram.getReviewedAt(),
                diagram.getVersion(),
                permissions.role(),
                permissions.canEdit(),
                permissions.canSubmit(),
                permissions.canReview(),
                permissions.canReopen(),
                permissions.canDelete());
    }
}
