package com.team.collaboration.dto;

import com.team.collaboration.entity.ConversationType;

import java.time.Instant;
import java.util.UUID;

public record ConversationResponse(
        UUID id,
        ConversationType type,
        String title,
        String projectId,
        String channelKey,
        String createdByUserId,
        Instant createdAt,
        Instant archivedAt,
        String groupManagerUserId,
        String directUserAId,
        String directUserBId
) {
}