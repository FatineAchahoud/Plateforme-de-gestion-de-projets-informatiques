package com.team.issue.dto;

import com.team.issue.entity.IssueCategory;
import com.team.issue.entity.IssuePriority;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/* Corps de POST /api/issues. priority est facultative (MEDIUM par défaut). */
public record CreateIssueRequest(
        @NotNull(message = "Le projet est obligatoire") Long projectId,
        @NotBlank(message = "Le titre est obligatoire")
        @Size(max = 150, message = "Le titre ne doit pas dépasser 150 caractères") String title,
        @Size(max = 5000, message = "La description ne doit pas dépasser 5000 caractères") String description,
        @NotNull(message = "La catégorie est obligatoire") IssueCategory category,
        IssuePriority priority) {
}
