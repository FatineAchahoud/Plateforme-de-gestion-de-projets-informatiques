package com.team.integration.dto;

import java.time.Instant;

/* issueState : "open" ou "closed", lu en direct chez GitHub (null dans la liste du projet, pour rester rapide) */
public record TaskIssueLinkResponse(
        Long taskId,
        Long projectId,
        Long issueNumber,
        String issueTitle,
        String issueState,
        String htmlUrl,
        Long linkedByUserId,
        Instant linkedAt) {
}