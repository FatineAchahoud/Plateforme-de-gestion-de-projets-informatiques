package com.team.project.dto;

import jakarta.validation.constraints.NotNull;

import java.util.Set;

public record UpdateProjectTechStacksRequest(
        @NotNull(message = "techStackIds set is required (may be empty)")
        Set<Long> techStackIds
) {
}
