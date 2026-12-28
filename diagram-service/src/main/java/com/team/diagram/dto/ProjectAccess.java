package com.team.diagram.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public record ProjectAccess(Long id, String name, String currentUserRole) {

    public boolean isAdmin() {
        return "ADMIN".equalsIgnoreCase(currentUserRole);
    }
}
