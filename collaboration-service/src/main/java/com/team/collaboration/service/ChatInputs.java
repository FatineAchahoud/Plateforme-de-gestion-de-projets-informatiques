package com.team.collaboration.service;

import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

final class ChatInputs {
    private ChatInputs() {}

    static String externalId(String input) {
        try {
            long value = Long.parseLong(input);
            if (value > 0 && Long.toString(value).equals(input)) {
                return input;
            }
        } catch (NumberFormatException ignored) {
            // Same public error for malformed and out-of-range identifiers.
        }
        throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Identifiant numérique positif attendu.");
    }

    static PageRequest page(int page, int size) {
        if (page < 0 || size < 1 || size > 100) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Page >= 0 et taille entre 1 et 100 requises.");
        }
        return PageRequest.of(page, size);
    }
}
