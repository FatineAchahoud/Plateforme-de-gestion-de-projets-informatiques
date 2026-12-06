package com.team.collaboration.dto;

import jakarta.validation.constraints.NotBlank;

public record AddParticipantRequest(

        @NotBlank(message = "L'utilisateur à ajouter est obligatoire.")
        String userId

) {
}