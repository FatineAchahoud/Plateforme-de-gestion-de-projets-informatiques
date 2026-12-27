package com.team.collaboration.dto;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record MessageHistoryResponse(
        List<MessageResponse> items,
        boolean hasNext,
        Instant nextBeforeSentAt,
        UUID nextBeforeId
) {

    public MessageHistoryResponse {
        items = List.copyOf(items);
    }
}