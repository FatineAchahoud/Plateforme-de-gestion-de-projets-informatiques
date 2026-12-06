package com.team.collaboration.dto;

import java.time.Instant;
import java.util.UUID;

public record ParticipantResponse(
        UUID id,
        UUID conversationId,
        String userId,
        Instant joinedAt,
        Instant leftAt
) {
}