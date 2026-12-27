package com.team.project.dto;

import com.team.project.entity.ProjectStatus;
import jakarta.validation.constraints.NotNull;

public record UpdateProjectStatusRequest(
        @NotNull(message = "Project status is required")
        ProjectStatus status
) {
}
