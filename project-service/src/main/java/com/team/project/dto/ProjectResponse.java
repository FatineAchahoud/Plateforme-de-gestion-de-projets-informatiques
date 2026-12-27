package com.team.project.dto;

import com.team.project.entity.Project;
import com.team.project.entity.ProjectRole;
import com.team.project.entity.ProjectStatus;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;

public record ProjectResponse(
        Long id,
        String name,
        String description,
        Long adminId,
        ProjectStatus status,
        LocalDate startDate,
        LocalDate deadline,
        boolean overdue,
        ProjectRole currentUserRole,
        long memberCount,
        List<TechStackResponse> techStacks,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
    public static ProjectResponse fromEntity(Project project, ProjectRole currentUserRole, long memberCount) {
        List<TechStackResponse> sortedStacks = project.getTechStacks().stream()
                .map(TechStackResponse::fromEntity)
                .sorted(Comparator.comparing(TechStackResponse::name, String.CASE_INSENSITIVE_ORDER))
                .toList();

        return new ProjectResponse(
                project.getId(),
                project.getName(),
                project.getDescription(),
                project.getAdminId(),
                project.getStatus(),
                project.getStartDate(),
                project.getDeadline(),
                project.isOverdue(),
                currentUserRole,
                memberCount,
                sortedStacks,
                project.getCreatedAt(),
                project.getUpdatedAt()
        );
    }
}
