package com.team.task.dto;

import com.team.task.entity.TaskPriority;
import com.team.task.entity.TaskType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public record TaskCreateRequest(
        @NotBlank(message = "Le titre est obligatoire")
        @Size(max = 150, message = "Le titre ne doit pas dépasser 150 caractères")
        String title,

        String description,

        @NotNull(message = "La priorité est obligatoire")
        TaskPriority priority,

        @NotNull(message = "Le type est obligatoire")
        TaskType type,

        @NotNull(message = "Le projet est obligatoire")
        Long projectId,

        Long assigneeId,

        LocalDate dueDate,

        @NotNull(message = "Le créateur est obligatoire")
        Long createdBy
) {}
