package com.team.integration.dto;

import java.util.List;

public record IssueResponse(
        Long number,
        String title,
        String state,
        String authorLogin,
        List<String> labels,
        int comments,
        String htmlUrl,
        String createdAt,
        String updatedAt) {
}