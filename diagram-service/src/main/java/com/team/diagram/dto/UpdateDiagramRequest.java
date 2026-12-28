package com.team.diagram.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record UpdateDiagramRequest(
        @NotBlank(message = "Le nom du diagramme est obligatoire")
        @Size(max = 120, message = "Le nom du diagramme ne doit pas dépasser 120 caractères")
        String name,
        String content,
        @NotNull(message = "La version du diagramme est obligatoire")
        Long version) {
}
