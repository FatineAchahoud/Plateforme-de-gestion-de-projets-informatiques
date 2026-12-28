package com.team.diagram.service;

import com.team.diagram.dto.ProjectAccess;
import com.team.diagram.entity.Diagram;
import com.team.diagram.entity.DiagramStatus;
import com.team.diagram.security.CurrentUser;

public record DiagramPermissions(
        String role,
        boolean canEdit,
        boolean canSubmit,
        boolean canReview,
        boolean canReopen,
        boolean canDelete) {

    public static DiagramPermissions of(Diagram diagram, ProjectAccess access, CurrentUser user) {
        boolean admin = access.isAdmin();
        DiagramStatus status = diagram.getStatus();
        boolean author = diagram.getAuthorId().equals(user.userId());
        return new DiagramPermissions(
                access.currentUserRole(),
                author && status.isEditable(),
                author && status.isEditable(),
                admin && status == DiagramStatus.PENDING,
                admin && status == DiagramStatus.APPROVED,
                admin || (author && status.isEditable()));
    }
}
