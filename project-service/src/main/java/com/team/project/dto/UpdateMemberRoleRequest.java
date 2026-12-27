package com.team.project.dto;

import com.team.project.entity.ProjectRole;
import jakarta.validation.constraints.NotNull;

public record UpdateMemberRoleRequest(
        @NotNull(message = "Project role is required")
        ProjectRole projectRole
) {
}
