package com.team.diagram.dto;

import com.team.diagram.entity.DiagramKind;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record CreateDiagramRequest(
        @NotBlank(message = "Le nom du diagramme est obligatoire")
        @Size(max = 120, message = "Le nom du diagramme ne doit pas dépasser 120 caractères")
        String name,
        @NotNull(message = "Le type de diagramme est obligatoire")
        DiagramKind kind,
        String content) {
}
