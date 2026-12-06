package com.team.collaboration.dto;

import java.util.List;

public record SliceResponse<T>(
        List<T> items,
        boolean hasNext
) {

    public SliceResponse {
        items = List.copyOf(items);
    }
}