package com.team.integration.dto;

public record CommitResponse(
        String sha,
        String message,
        String authorName,
        String authorLogin,
        String date,
        String htmlUrl) {
}