package com.team.collaboration.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import org.hibernate.validator.constraints.CodePointLength;

public record SendMessageRequest(

        @NotBlank(message = "Le message ne doit pas être vide.")
        @Pattern(regexp = "[^\\x00]*") @CodePointLength(
                max = 4000,
                message = "Le message ne doit pas dépasser 4 000 caractères."
        )
        String content

) {
}