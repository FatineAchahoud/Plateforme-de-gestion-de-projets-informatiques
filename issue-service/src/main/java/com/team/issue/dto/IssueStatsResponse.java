package com.team.issue.dto;

import java.util.Map;

/*
 * GET /api/issues/stats?projectId= : les chiffres des problèmes d'un projet.
 * Utilisé par l'écran et par dashboard-service. Chaque map contient TOUTES les valeurs de l'énumération (0 compris).
 * open = problèmes non traités (OPEN ou IN_PROGRESS).
 */
public record IssueStatsResponse(
        Long projectId,
        long total,
        long open,
        long unassigned,
        Map<String, Long> byStatus,
        Map<String, Long> byPriority,
        Map<String, Long> byCategory) {
}
