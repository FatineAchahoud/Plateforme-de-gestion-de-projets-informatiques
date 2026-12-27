package com.team.project.service;

import com.team.project.dto.AddMemberRequest;
import com.team.project.dto.ProjectMemberResponse;
import com.team.project.entity.Project;
import com.team.project.entity.ProjectMember;
import com.team.project.entity.ProjectRole;
import com.team.project.exception.BusinessRuleException;
import com.team.project.exception.DuplicateResourceException;
import com.team.project.exception.ResourceNotFoundException;
import com.team.project.repository.ProjectMemberRepository;
import com.team.project.repository.ProjectRepository;
import com.team.project.security.AuthenticatedUser;
import com.team.project.security.ProjectAuthorizationService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class ProjectMemberService {

    private final ProjectRepository projectRepository;
    private final ProjectMemberRepository memberRepository;
    private final ProjectAuthorizationService authorizationService;

    @Transactional(readOnly = true)
    public List<ProjectMemberResponse> listMembers(Long projectId, AuthenticatedUser currentUser) {
        authorizationService.requireMember(projectId, currentUser.userId());
        return memberRepository.findByProjectIdOrderByJoinedAtAsc(projectId).stream()
                .map(ProjectMemberResponse::fromEntity)
                .toList();
    }

    @Transactional
    public ProjectMemberResponse addMember(Long projectId, AddMemberRequest request, AuthenticatedUser currentUser) {
        authorizationService.requireAdmin(projectId, currentUser.userId());
        Project project = authorizationService.requireProjectExists(projectId);

        if (memberRepository.existsByProjectIdAndUserId(projectId, request.userId())) {
            throw new DuplicateResourceException(
                    "User " + request.userId() + " is already a member of project " + projectId
            );
        }

        ProjectMember created = memberRepository.save(ProjectMember.builder()
                .project(project)
                .userId(request.userId())
                .userEmail(request.userEmail())
                .projectRole(request.projectRole() == null ? ProjectRole.USER : request.projectRole())
                .build());

        return ProjectMemberResponse.fromEntity(created);
    }

    @Transactional
    public ProjectMemberResponse updateMemberRole(
            Long projectId,
            Long targetUserId,
            ProjectRole newRole,
            AuthenticatedUser currentUser
    ) {
        authorizationService.requireAdmin(projectId, currentUser.userId());

        ProjectMember target = memberRepository.findByProjectIdAndUserId(projectId, targetUserId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "User " + targetUserId + " is not a member of project " + projectId
                ));

        if (target.getProjectRole() == ProjectRole.ADMIN && newRole != ProjectRole.ADMIN) {
            ensureNotLastAdmin(projectId, "Cannot demote the last administrator of the project");
            reassignPrimaryAdminIfNeeded(projectId, targetUserId);
        }

        target.setProjectRole(newRole);
        return ProjectMemberResponse.fromEntity(memberRepository.save(target));
    }

    @Transactional
    public void removeMember(Long projectId, Long targetUserId, AuthenticatedUser currentUser) {
        authorizationService.requireAdmin(projectId, currentUser.userId());

        ProjectMember target = memberRepository.findByProjectIdAndUserId(projectId, targetUserId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "User " + targetUserId + " is not a member of project " + projectId
                ));

        if (target.getProjectRole() == ProjectRole.ADMIN) {
            ensureNotLastAdmin(projectId, "Cannot remove the last administrator of the project");
            reassignPrimaryAdminIfNeeded(projectId, targetUserId);
        }

        memberRepository.delete(target);
    }

    @Transactional
    public void leaveProject(Long projectId, AuthenticatedUser currentUser) {
        ProjectMember self = authorizationService.requireMember(projectId, currentUser.userId());

        if (self.getProjectRole() == ProjectRole.ADMIN) {
            ensureNotLastAdmin(
                    projectId,
                    "You are the sole administrator. Promote another member to ADMIN or delete the project before leaving."
            );
            reassignPrimaryAdminIfNeeded(projectId, currentUser.userId());
        }

        memberRepository.delete(self);
    }

    private void ensureNotLastAdmin(Long projectId, String errorMessage) {
        long adminCount = memberRepository.countByProjectIdAndProjectRole(projectId, ProjectRole.ADMIN);
        if (adminCount <= 1) {
            throw new BusinessRuleException(errorMessage, HttpStatus.CONFLICT);
        }
    }

    private void reassignPrimaryAdminIfNeeded(Long projectId, Long departingAdminUserId) {
        Project project = authorizationService.requireProjectExists(projectId);
        if (!departingAdminUserId.equals(project.getAdminId())) {
            return;
        }
        memberRepository.findByProjectIdOrderByJoinedAtAsc(projectId).stream()
                .filter(m -> m.getProjectRole() == ProjectRole.ADMIN && !m.getUserId().equals(departingAdminUserId))
                .findFirst()
                .ifPresent(nextAdmin -> {
                    project.setAdminId(nextAdmin.getUserId());
                    projectRepository.save(project);
                });
    }
}
