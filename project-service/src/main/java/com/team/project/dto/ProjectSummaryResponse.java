package com.team.project.dto;

import com.team.project.entity.ProjectStatus;

import java.time.LocalDate;
import java.util.List;

public record ProjectSummaryResponse(
        Long id,
        String name,
        ProjectStatus status,
        Long adminId,
        LocalDate startDate,
        LocalDate deadline,
        boolean overdue,
        long memberCount,
        long adminCount,
        List<TechStackResponse> techStacks
) {
}
