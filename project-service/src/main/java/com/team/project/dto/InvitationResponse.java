package com.team.project.dto;

import com.team.project.entity.Invitation;
import com.team.project.entity.InvitationStatus;
import com.team.project.entity.InvitationType;
import com.team.project.entity.ProjectRole;

import java.time.LocalDateTime;

public record InvitationResponse(
        Long id,
        Long projectId,
        String projectName,
        Long invitedBy,
        String invitedEmail,
        String invitationToken,
        String inviteUrl,
        InvitationType type,
        ProjectRole proposedRole,
        InvitationStatus status,
        LocalDateTime expirationDate,
        LocalDateTime createdAt,
        LocalDateTime respondedAt
) {
    public static InvitationResponse fromEntity(Invitation inv, String baseUrl) {
        String cleanBase = baseUrl != null && baseUrl.endsWith("/")
                ? baseUrl.substring(0, baseUrl.length() - 1)
                : baseUrl;
        String url = (cleanBase == null || cleanBase.isBlank())
                ? inv.getInvitationToken()
                : cleanBase + "/" + inv.getInvitationToken();

        return new InvitationResponse(
                inv.getId(),
                inv.getProject().getId(),
                inv.getProject().getName(),
                inv.getInvitedBy(),
                inv.getInvitedEmail(),
                inv.getInvitationToken(),
                url,
                inv.getType(),
                inv.getProposedRole(),
                inv.getStatus(),
                inv.getExpirationDate(),
                inv.getCreatedAt(),
                inv.getRespondedAt()
        );
    }
}
