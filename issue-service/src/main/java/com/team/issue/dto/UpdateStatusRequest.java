package com.team.issue.dto;

import com.team.issue.entity.IssueStatus;

import jakarta.validation.constraints.NotNull;

/* Corps de PUT /api/issues/{id}/status */
public record UpdateStatusRequest(@NotNull(message = "Le statut est obligatoire") IssueStatus status) {
}
