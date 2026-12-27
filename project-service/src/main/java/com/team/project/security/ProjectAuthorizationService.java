package com.team.project.security;

import com.team.project.entity.Project;
import com.team.project.entity.ProjectMember;
import com.team.project.entity.ProjectRole;
import com.team.project.exception.ProjectAccessDeniedException;
import com.team.project.exception.ResourceNotFoundException;
import com.team.project.repository.ProjectMemberRepository;
import com.team.project.repository.ProjectRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ProjectAuthorizationService {

    private final ProjectRepository projectRepository;
    private final ProjectMemberRepository projectMemberRepository;

    public Project requireProjectExists(Long projectId) {
        return projectRepository.findById(projectId)
                .orElseThrow(() -> new ResourceNotFoundException("Project not found with id: " + projectId));
    }

    public ProjectMember requireMember(Long projectId, Long userId) {
        if (!projectRepository.existsById(projectId)) {
            throw new ResourceNotFoundException("Project not found with id: " + projectId);
        }
        return projectMemberRepository.findByProjectIdAndUserId(projectId, userId)
                .orElseThrow(() -> new ProjectAccessDeniedException(
                        "You are not a member of project " + projectId
                ));
    }

    public ProjectMember requireAdmin(Long projectId, Long userId) {
        ProjectMember member = requireMember(projectId, userId);
        if (member.getProjectRole() != ProjectRole.ADMIN) {
            throw new ProjectAccessDeniedException(
                    "Only project administrators can perform this action on project " + projectId
            );
        }
        return member;
    }

    public Optional<ProjectRole> findUserRole(Long projectId, Long userId) {
        return projectMemberRepository.findByProjectIdAndUserId(projectId, userId)
                .map(ProjectMember::getProjectRole);
    }
}
