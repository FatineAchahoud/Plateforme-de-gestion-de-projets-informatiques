package com.team.diagram.entity;

public enum DiagramStatus {
    DRAFT,
    PENDING,
    APPROVED,
    REJECTED;

    public boolean isEditable() {
        return this != APPROVED;
    }
}
