package com.team.integration.dto;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

@JsonIgnoreProperties(ignoreUnknown = true)
public record GithubIssue(
        Long number,
        String title,
        String state,
        String body,
        @JsonProperty("html_url") String htmlUrl,
        Account user,
        List<Label> labels,
        int comments,
        @JsonProperty("pull_request") Object pullRequest,   /* présent seulement si c'est une PR */
        @JsonProperty("created_at") String createdAt,
        @JsonProperty("updated_at") String updatedAt) {

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Account(String login) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Label(String name) {
    }

    public boolean isPullRequest() {
        return pullRequest != null;
    }
}