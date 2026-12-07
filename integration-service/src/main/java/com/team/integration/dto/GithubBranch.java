package com.team.integration.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

@JsonIgnoreProperties(ignoreUnknown = true)
public record GithubBranch(
        String name,
        Commit commit,
        @JsonProperty("protected") boolean isProtected) {

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Commit(String sha) {
    }
}