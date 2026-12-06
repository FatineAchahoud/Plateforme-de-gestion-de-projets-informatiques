package com.team.project.dto;

import com.team.project.entity.TechCategory;
import com.team.project.entity.TechStack;

public record TechStackResponse(
        Long id,
        String name,
        TechCategory category
) {
    public static TechStackResponse fromEntity(TechStack stack) {
        return new TechStackResponse(stack.getId(), stack.getName(), stack.getCategory());
    }
}
