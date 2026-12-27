package com.team.task.dto;

import com.team.task.entity.TaskHistory;

import java.time.LocalDateTime;

public record TaskHistoryResponse(
        Long id,
        Long taskId,
        String fieldName,
        String oldValue,
        String newValue,
        Long changedBy,
        LocalDateTime changedAt
) {
    public static TaskHistoryResponse from(TaskHistory h) {
        return new TaskHistoryResponse(
                h.getId(),
                h.getTask().getId(),
                h.getFieldName(),
                h.getOldValue(),
                h.getNewValue(),
                h.getChangedBy(),
                h.getChangedAt()
        );
    }
}