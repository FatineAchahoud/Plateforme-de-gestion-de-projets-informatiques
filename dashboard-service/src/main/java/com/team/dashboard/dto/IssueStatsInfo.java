package com.team.dashboard.dto;

import java.util.Map;

/* Réponse de issue-service GET /api/issues/stats?projectId= */
public record IssueStatsInfo(long total, long open, Map<String, Long> byStatus, Map<String, Long> byPriority,
                             Map<String, Long> byCategory) {
}
