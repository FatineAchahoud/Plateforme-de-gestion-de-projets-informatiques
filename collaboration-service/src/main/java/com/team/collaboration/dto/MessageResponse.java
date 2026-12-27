package com.team.collaboration.dto;

import java.time.Instant;
import java.util.UUID;

public record MessageResponse(
        UUID id,
        UUID conversationId,
        String senderUserId,
        String content,
        Instant sentAt
) {
}