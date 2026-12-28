package com.team.diagram.dto;

import java.time.Instant;

import com.team.diagram.entity.Diagram;
import com.team.diagram.entity.DiagramKind;
import com.team.diagram.entity.DiagramStatus;

public record DiagramSummaryResponse(
        Long id,
        Long projectId,
        String name,
        DiagramKind kind,
        DiagramStatus status,
        Long authorId,
        Long lastEditorId,
        Instant updatedAt,
        Long version) {

    public static DiagramSummaryResponse from(Diagram diagram) {
        return new DiagramSummaryResponse(
                diagram.getId(),
                diagram.getProjectId(),
                diagram.getName(),
                diagram.getKind(),
                diagram.getStatus(),
                diagram.getAuthorId(),
                diagram.getLastEditorId(),
                diagram.getUpdatedAt(),
                diagram.getVersion());
    }
}
