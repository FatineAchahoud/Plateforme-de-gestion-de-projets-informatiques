package com.team.project.dto;

import com.team.project.entity.TechCategory;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record CreateTechStackRequest(
        @NotBlank(message = "Technology name is required")
        @Size(min = 1, max = 100, message = "Technology name must be between 1 and 100 characters")
        String name,

        @NotNull(message = "Technology category is required")
        TechCategory category
) {
}
