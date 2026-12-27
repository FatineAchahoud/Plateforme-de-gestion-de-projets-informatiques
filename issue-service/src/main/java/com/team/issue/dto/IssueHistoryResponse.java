package com.team.issue.dto;

import java.time.LocalDateTime;

import com.team.issue.entity.IssueHistory;

public record IssueHistoryResponse(
        Long id,
        Long issueId,
        String field,
        String oldValue,
        String newValue,
        Long changedBy,
        LocalDateTime changedAt) {

    public static IssueHistoryResponse from(IssueHistory history) {
        return new IssueHistoryResponse(
                history.getId(),
                history.getIssueId(),
                history.getField(),
                history.getOldValue(),
                history.getNewValue(),
                history.getChangedBy(),
                history.getChangedAt());
    }
}
