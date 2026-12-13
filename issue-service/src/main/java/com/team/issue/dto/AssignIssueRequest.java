package com.team.issue.dto;

/* Corps de PUT /api/issues/{id}/assignee. assigneeId = null : on retire l'assignation. */
public record AssignIssueRequest(Long assigneeId) {
}
