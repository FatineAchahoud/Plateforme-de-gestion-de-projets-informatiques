package com.team.integration.dto;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;



/* But : Que JavaFX puisse afficher « tes dépôts » pour en choisir un à lier à un projet */
@JsonIgnoreProperties(ignoreUnknown = true)
public record GithubInstallationsResponse(List<Installation> installations) {

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Installation(Long id) {
    }
}