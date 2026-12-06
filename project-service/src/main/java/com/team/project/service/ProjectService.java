package com.team.project.service;

import com.team.project.dto.CreateProjectRequest;
import com.team.project.dto.PagedResult;
import com.team.project.dto.ProjectResponse;
import com.team.project.dto.UpdateProjectRequest;
import com.team.project.entity.*;
import com.team.project.exception.BusinessRuleException;
import com.team.project.exception.ResourceNotFoundException;
import com.team.project.repository.*;
import com.team.project.security.AuthenticatedUser;
import com.team.project.security.ProjectAuthorizationService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.*;

@Service
@RequiredArgsConstructor
public class ProjectService {

    private final ProjectRepository projects;
    private final ProjectMemberRepository members;
    private final TechStackRepository stacks;
    private final ProjectAuthorizationService authorization;

    @Transactional
    public ProjectResponse create(CreateProjectRequest input, AuthenticatedUser currentUser) {
        checkDateOrder(input.startDate(), input.deadline());

        Project created = projects.save(Project.builder()
                .name(input.name().trim())
                .description(trimOrNull(input.description()))
                .adminId(currentUser.userId())
                .status(input.status() == null ? ProjectStatus.PLANNING : input.status())
                .startDate(input.startDate())
                .deadline(input.deadline())
                .techStacks(resolveStacks(input.techStackIds()))
                .build());

        members.save(ProjectMember.builder()
                .project(created)
                .userId(currentUser.userId())
                .userEmail(currentUser.normalizedEmail())
                .projectRole(ProjectRole.ADMIN)
                .build());

        return ProjectResponse.fromEntity(created, ProjectRole.ADMIN, 1L);
    }

    @Transactional(readOnly = true)
    public PagedResult<ProjectResponse> searchUserProjects(
            AuthenticatedUser currentUser,
            ProjectStatus status,
            String search,
            Long techStackId,
            ProjectRole role,
            Pageable pageable
    ) {
        Page<Project> page = projects.findAll(
                ProjectSpecifications.forUserWithFilters(currentUser.userId(), status, search, techStackId, role),
                pageable
        );

        Map<Long, ProjectRole> rolesByProject = new HashMap<>();
        members.findByUserId(currentUser.userId())
                .forEach(pm -> rolesByProject.putIfAbsent(pm.getProject().getId(), pm.getProjectRole()));

        return PagedResult.of(page.map(item -> ProjectResponse.fromEntity(
                item,
                rolesByProject.get(item.getId()),
                members.countByProjectId(item.getId())
        )));
    }

    @Transactional(readOnly = true)
    public ProjectResponse getOne(Long projectId, AuthenticatedUser currentUser) {
        ProjectMember membership = authorization.requireMember(projectId, currentUser.userId());
        Project project = fetchWithStacks(projectId);
        return ProjectResponse.fromEntity(project, membership.getProjectRole(), members.countByProjectId(projectId));
    }

    @Transactional
    public ProjectResponse update(Long projectId, UpdateProjectRequest input, AuthenticatedUser currentUser) {
        ProjectMember adminMembership = authorization.requireAdmin(projectId, currentUser.userId());
        checkDateOrder(input.startDate(), input.deadline());

        Project project = fetchWithStacks(projectId);
        project.setName(input.name().trim());
        project.setDescription(trimOrNull(input.description()));
        if (input.status() != null) {
            project.setStatus(input.status());
        }
        project.setStartDate(input.startDate());
        project.setDeadline(input.deadline());

        Project updated = projects.save(project);
        return ProjectResponse.fromEntity(updated, adminMembership.getProjectRole(), members.countByProjectId(projectId));
    }

    @Transactional
    public ProjectResponse updateStatus(Long projectId, ProjectStatus status, AuthenticatedUser currentUser) {
        ProjectMember adminMembership = authorization.requireAdmin(projectId, currentUser.userId());
        Project project = fetchWithStacks(projectId);
        project.setStatus(status);
        return ProjectResponse.fromEntity(projects.save(project), adminMembership.getProjectRole(), members.countByProjectId(projectId));
    }

    @Transactional
    public void remove(Long projectId, AuthenticatedUser currentUser) {
        authorization.requireAdmin(projectId, currentUser.userId());
        projects.delete(authorization.requireProjectExists(projectId));
    }

    private Project fetchWithStacks(Long projectId) {
        return projects.findWithTechStacksById(projectId)
                .orElseThrow(() -> new ResourceNotFoundException("Project not found: " + projectId));
    }

    private void checkDateOrder(LocalDate startDate, LocalDate deadline) {
        if (startDate != null && deadline != null && deadline.isBefore(startDate)) {
            throw new BusinessRuleException("Deadline cannot precede start date");
        }
    }

    private Set<TechStack> resolveStacks(Set<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return new LinkedHashSet<>();
        }
        List<TechStack> loaded = stacks.findAllById(ids);
        if (loaded.size() != ids.size()) {
            throw new ResourceNotFoundException("Some specified tech stack IDs were not found");
        }
        return new LinkedHashSet<>(loaded);
    }

    private String trimOrNull(String raw) {
        if (raw == null) {
            return null;
        }
        String s = raw.trim();
        return s.isEmpty() ? null : s;
    }
}
