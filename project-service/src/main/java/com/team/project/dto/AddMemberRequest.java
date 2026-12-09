package com.team.project.dto;

import com.team.project.entity.ProjectRole;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record AddMemberRequest(
        @NotNull(message = "User ID is required")
        @Positive(message = "User ID must be positive")
        Long userId,

        @Email(message = "User email must be valid")
        String userEmail,

        ProjectRole projectRole
) {
}
