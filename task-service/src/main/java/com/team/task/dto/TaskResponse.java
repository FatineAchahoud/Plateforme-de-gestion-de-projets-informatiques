package com.team.task.dto;

import com.team.task.entity.Task;
import com.team.task.entity.TaskPriority;
import com.team.task.entity.TaskStatus;
import com.team.task.entity.TaskType;

import java.time.LocalDate;
import java.time.LocalDateTime;

public record TaskResponse(
        Long id,
        String title,
        String description,
        TaskStatus status,
        TaskPriority priority,
        TaskType type,
        Long projectId,
        Long assigneeId,
        Long createdBy,
        LocalDate dueDate,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
    public static TaskResponse from(Task task) {
        return new TaskResponse(
                task.getId(),
                task.getTitle(),
                task.getDescription(),
                task.getStatus(),
                task.getPriority(),
                task.getType(),
                task.getProjectId(),
                task.getAssigneeId(),
                task.getCreatedBy(),
                task.getDueDate(),
                task.getCreatedAt(),
                task.getUpdatedAt()
        );
    }
}
