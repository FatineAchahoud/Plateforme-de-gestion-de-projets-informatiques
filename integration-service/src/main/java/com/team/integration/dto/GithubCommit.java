package com.team.integration.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

@JsonIgnoreProperties(ignoreUnknown = true)
public record GithubCommit(
        String sha,
        @JsonProperty("html_url") String htmlUrl,
        Details commit,
        Account author) {

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Details(String message, Person author) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Person(String name, String date) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Account(String login) {
    }
}