package com.team.integration.client;

import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import com.team.integration.dto.GithubUserResponse;

@Component
public class GithubApiClient {

    private final RestClient restClient;

    public GithubApiClient() {
        this.restClient = RestClient.builder()
                .baseUrl("https://api.github.com")
                .defaultHeader("Accept", "application/vnd.github+json")
                .defaultHeader("X-GitHub-Api-Version", "2026-03-10")
                .defaultHeader("User-Agent", "integration-service")
                .build();
    }

    public GithubUserResponse getAuthenticatedUser(String accessToken) {
        return restClient.get()
                .uri("/user")
                .header("Authorization", "Bearer " + accessToken)
                .retrieve()
                .body(GithubUserResponse.class);
    }
}