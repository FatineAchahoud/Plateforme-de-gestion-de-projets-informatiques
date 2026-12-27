package com.team.collaboration.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import org.hibernate.validator.constraints.CodePointLength;

public record CreateProjectConversationRequest(

        @NotBlank(message = "Le projet est obligatoire.")
        String projectId,

        @NotBlank(message = "La clé du canal est obligatoire.")
        @Pattern(
                regexp = "^[a-z0-9][a-z0-9-]{0,63}$",
                message = "La clé doit contenir 1 à 64 caractères : "
                        + "minuscules, chiffres ou tirets."
        )
        String channelKey,

        @NotBlank(message = "Le titre est obligatoire.")
        @Pattern(regexp = "[^\\x00]*") @CodePointLength(
                max = 120,
                message = "Le titre ne doit pas dépasser 120 caractères."
        )
        String title

) {
}