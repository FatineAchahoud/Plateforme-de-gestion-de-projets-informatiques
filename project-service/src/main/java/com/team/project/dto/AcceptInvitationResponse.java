package com.team.project.dto;

public record AcceptInvitationResponse(
        InvitationResponse invitation,
        ProjectMemberResponse membership
) {
}
