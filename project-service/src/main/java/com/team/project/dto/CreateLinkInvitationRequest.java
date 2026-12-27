package com.team.project.dto;

import com.team.project.entity.ProjectRole;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

public record CreateLinkInvitationRequest(
        ProjectRole proposedRole,

        @Min(value = 1, message = "Expiration must be at least 1 day")
        @Max(value = 90, message = "Expiration cannot exceed 90 days")
        Integer expiresInDays
) {
}
