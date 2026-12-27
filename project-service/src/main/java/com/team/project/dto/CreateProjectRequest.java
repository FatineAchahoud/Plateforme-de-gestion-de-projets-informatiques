package com.team.project.dto;

import com.team.project.entity.ProjectStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.util.Set;

public record CreateProjectRequest(
        @NotBlank(message = "Project name must not be blank")
        @Size(min = 2, max = 150, message = "Project name must be between 2 and 150 characters")
        String name,

        @Size(max = 5000, message = "Description must not exceed 5000 characters")
        String description,

        ProjectStatus status,
        LocalDate startDate,
        LocalDate deadline,
        Set<Long> techStackIds
) {
}
