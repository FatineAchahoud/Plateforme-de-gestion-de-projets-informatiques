package com.team.dashboard.dto;

/*
 * Les tâches d'UN membre (réservé aux ADMIN du projet).
 * userId = null : la ligne "Non assignées".
 */
public record MemberTaskStats(
        Long userId,
        String label,
        long total,
        long done,
        long inProgress,
        long notStarted,
        long overdue,
        int progressPercent) {
}
