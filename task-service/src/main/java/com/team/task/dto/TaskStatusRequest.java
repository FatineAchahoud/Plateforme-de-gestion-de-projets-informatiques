package com.team.task.dto;

import com.team.task.entity.TaskStatus;
import jakarta.validation.constraints.NotNull;

public record TaskStatusRequest(
        @NotNull(message = "Le statut est obligatoire")
        TaskStatus status
) {}
