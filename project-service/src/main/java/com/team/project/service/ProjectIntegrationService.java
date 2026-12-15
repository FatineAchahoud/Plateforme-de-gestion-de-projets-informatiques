package com.team.project.service;

import com.team.project.dto.*;
import com.team.project.entity.*;
import com.team.project.exception.ResourceNotFoundException;
import com.team.project.repository.ProjectMemberRepository;
import com.team.project.repository.ProjectRepository;
import com.team.project.security.AuthenticatedUser;
import com.team.project.security.ProjectAuthorizationService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ProjectIntegrationService {

    private final ProjectRepository projectRepository;
    private final ProjectMemberRepository memberRepository;
    private final ProjectAuthorizationService authorizationService;

    public ProjectExistsResponse checkExists(Long projectId) {
        return new ProjectExistsResponse(projectId, projectRepository.existsById(projectId));
    }

    public ProjectAccessResponse checkAccess(Long projectId, Long userId) {
        boolean exists = projectRepository.existsById(projectId);
        if (!exists) {
            return new ProjectAccessResponse(projectId, userId, false, false, false, null);
        }
        Optional<ProjectRole> role = authorizationService.findUserRole(projectId, userId);
        return new ProjectAccessResponse(
                projectId,
                userId,
                true,
                role.isPresent(),
                role.map(r -> r == ProjectRole.ADMIN).orElse(false),
                role.orElse(null)
        );
    }

    public List<Long> getMemberIds(Long projectId) {
        authorizationService.requireProjectExists(projectId);
        return memberRepository.findUserIdsByProjectId(projectId);
    }

    public List<Long> getUserProjectIds(Long userId) {
        return memberRepository.findProjectIdsByUserId(userId);
    }

    public ProjectSummaryResponse getProjectSummaryForMember(Long projectId, AuthenticatedUser currentUser) {
        authorizationService.requireMember(projectId, currentUser.userId());
        return buildProjectSummary(projectId);
    }

    public ProjectSummaryResponse getProjectSummaryInternal(Long projectId) {
        return buildProjectSummary(projectId);
    }

    public ProjectStatsResponse getUserStats(Long userId) {
        List<Project> userProjects = projectRepository.findAllWithTechStacksByMemberUserId(userId);
        List<ProjectMember> memberships = memberRepository.findByUserId(userId);

        long planning = 0;
        long inProgress = 0;
        long onHold = 0;
        long completed = 0;
        long archived = 0;
        long overdue = 0;
        Map<String, Long> stackCounts = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);

        for (Project p : userProjects) {
            switch (p.getStatus()) {
                case PLANNING -> planning++;
                case IN_PROGRESS -> inProgress++;
                case ON_HOLD -> onHold++;
                case COMPLETED -> completed++;
                case ARCHIVED -> archived++;
            }
            if (p.isOverdue()) {
                overdue++;
            }
            for (TechStack stack : p.getTechStacks()) {
                stackCounts.merge(stack.getName(), 1L, Long::sum);
            }
        }

        long asAdmin = memberships.stream().filter(m -> m.getProjectRole() == ProjectRole.ADMIN).count();
        long asUser = memberships.stream().filter(m -> m.getProjectRole() == ProjectRole.USER).count();

        return new ProjectStatsResponse(
                userProjects.size(),
                planning,
                inProgress,
                onHold,
                completed,
                archived,
                overdue,
                asAdmin,
                asUser,
                stackCounts
        );
    }

    private ProjectSummaryResponse buildProjectSummary(Long projectId) {
        Project project = projectRepository.findWithTechStacksById(projectId)
                .orElseThrow(() -> new ResourceNotFoundException("Project not found with id: " + projectId));

        long memberCount = memberRepository.countByProjectId(projectId);
        long adminCount = memberRepository.countByProjectIdAndProjectRole(projectId, ProjectRole.ADMIN);
        List<TechStackResponse> stacks = project.getTechStacks().stream()
                .map(TechStackResponse::fromEntity)
                .sorted(Comparator.comparing(TechStackResponse::name, String.CASE_INSENSITIVE_ORDER))
                .toList();

        return new ProjectSummaryResponse(
                project.getId(),
                project.getName(),
                project.getStatus(),
                project.getAdminId(),
                project.getStartDate(),
                project.getDeadline(),
                project.isOverdue(),
                memberCount,
                adminCount,
                stacks
        );
    }
}
