package com.team.dashboard.dto;

import java.util.List;
import java.util.Map;

/*
 * Les chiffres d'un ensemble de tâches.
 * notStarted = TO_DO ; inProgress = IN_PROGRESS + IN_REVIEW ; done = DONE ;
 * unknown = statut absent ou inconnu (compté dans total, jamais d'erreur) ;
 * overdue = échéance passée et pas DONE ; progressPercent = done / total * 100 (0 si aucune tâche).
 * byStatus : nombre de tâches pour chaque statut brut reçu (TO_DO, IN_REVIEW, ... et les inconnus).
 */
public record TaskCounts(
        long total,
        long done,
        long inProgress,
        long notStarted,
        long overdue,
        long unknown,
        int progressPercent,
        Map<String, Long> byStatus,
        List<String> unknownStatuses) {
}
