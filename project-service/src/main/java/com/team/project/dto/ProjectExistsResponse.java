package com.team.project.dto;

public record ProjectExistsResponse(
        Long projectId,
        boolean exists
) {
}
