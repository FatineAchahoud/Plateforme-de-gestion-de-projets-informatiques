package com.team.project.dto;

import com.team.project.entity.ProjectMember;
import com.team.project.entity.ProjectRole;

import java.time.LocalDateTime;

public record ProjectMemberResponse(
        Long id,
        Long projectId,
        Long userId,
        String userEmail,
        ProjectRole projectRole,
        LocalDateTime joinedAt
) {
    public static ProjectMemberResponse fromEntity(ProjectMember member) {
        return new ProjectMemberResponse(
                member.getId(),
                member.getProject().getId(),
                member.getUserId(),
                member.getUserEmail(),
                member.getProjectRole(),
                member.getJoinedAt()
        );
    }
}
