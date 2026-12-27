package com.team.issue.entity;

/* Cycle de vie d'un problème : OPEN -> IN_PROGRESS -> RESOLVED -> CLOSED (on peut aussi le rouvrir) */
public enum IssueStatus {
    OPEN,
    IN_PROGRESS,
    RESOLVED,
    CLOSED;

    /* RESOLVED et CLOSED : le problème est traité */
    public boolean isFinished() {
        return this == RESOLVED || this == CLOSED;
    }
}
