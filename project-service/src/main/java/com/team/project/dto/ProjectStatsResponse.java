package com.team.project.dto;

import java.util.Map;

public record ProjectStatsResponse(
        long totalProjects,
        long planningCount,
        long inProgressCount,
        long onHoldCount,
        long completedCount,
        long archivedCount,
        long overdueCount,
        long adminProjectsCount,
        long memberProjectsCount,
        Map<String, Long> techStackUsage
) {
}
