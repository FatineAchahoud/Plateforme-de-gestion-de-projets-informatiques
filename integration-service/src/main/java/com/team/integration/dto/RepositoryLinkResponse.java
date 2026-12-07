package com.team.integration.dto;

import java.time.Instant;

public record RepositoryLinkResponse(
        Long projectId,
        Long githubRepoId,
        String fullName,
        String htmlUrl,
        Long linkedByUserId,
        Instant linkedAt) {
}