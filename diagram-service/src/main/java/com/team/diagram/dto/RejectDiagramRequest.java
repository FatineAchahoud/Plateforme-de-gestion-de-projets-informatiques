package com.team.diagram.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RejectDiagramRequest(
        @NotBlank(message = "Le motif du refus est obligatoire")
        @Size(max = 1000, message = "Le motif du refus ne doit pas dépasser 1000 caractères")
        String reason) {
}
