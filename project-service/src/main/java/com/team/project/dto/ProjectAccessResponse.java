package com.team.project.dto;

import com.team.project.entity.ProjectRole;

public record ProjectAccessResponse(
        Long projectId,
        Long userId,
        boolean projectExists,
        boolean member,
        boolean admin,
        ProjectRole role
) {
}
