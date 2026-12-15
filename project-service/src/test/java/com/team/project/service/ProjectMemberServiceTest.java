package com.team.project.service;

import com.team.project.dto.AddMemberRequest;
import com.team.project.dto.ProjectMemberResponse;
import com.team.project.entity.Project;
import com.team.project.entity.ProjectMember;
import com.team.project.entity.ProjectRole;
import com.team.project.exception.BusinessRuleException;
import com.team.project.exception.DuplicateResourceException;
import com.team.project.repository.ProjectMemberRepository;
import com.team.project.repository.ProjectRepository;
import com.team.project.security.AuthenticatedUser;
import com.team.project.security.ProjectAuthorizationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ProjectMemberServiceTest {

    @Mock
    private ProjectRepository projectRepository;

    @Mock
    private ProjectMemberRepository memberRepository;

    @Mock
    private ProjectAuthorizationService authorizationService;

    @InjectMocks
    private ProjectMemberService memberService;

    private Project project;
    private AuthenticatedUser adminActor;
    private ProjectMember adminMember;

    @BeforeEach
    void setUp() {
        project = Project.builder().id(10L).name("Platform").adminId(1L).build();
        adminActor = new AuthenticatedUser(1L, "rabie@team.com", "USER");
        adminMember = ProjectMember.builder()
                .id(100L)
                .project(project)
                .userId(1L)
                .userEmail("rabie@team.com")
                .projectRole(ProjectRole.ADMIN)
                .build();
    }

    @Test
    void addMember_shouldRejectDuplicateMember() {
        when(authorizationService.requireAdmin(10L, 1L)).thenReturn(adminMember);
        when(authorizationService.requireProjectExists(10L)).thenReturn(project);
        when(memberRepository.existsByProjectIdAndUserId(10L, 2L)).thenReturn(true);

        var request = new AddMemberRequest(2L, "nada@team.com", ProjectRole.USER);

        assertThatThrownBy(() -> memberService.addMember(10L, request, adminActor))
                .isInstanceOf(DuplicateResourceException.class);
        verify(memberRepository, never()).save(any());
    }

    @Test
    void updateMemberRole_shouldBlockDemotingLastAdmin() {
        when(authorizationService.requireAdmin(10L, 1L)).thenReturn(adminMember);
        when(memberRepository.findByProjectIdAndUserId(10L, 1L)).thenReturn(Optional.of(adminMember));
        when(memberRepository.countByProjectIdAndProjectRole(10L, ProjectRole.ADMIN)).thenReturn(1L);

        assertThatThrownBy(() -> memberService.updateMemberRole(10L, 1L, ProjectRole.USER, adminActor))
                .isInstanceOf(BusinessRuleException.class)
                .extracting(ex -> ((BusinessRuleException) ex).getStatus())
                .isEqualTo(HttpStatus.CONFLICT);
    }

    @Test
    void updateMemberRole_shouldReassignPrimaryAdminWhenAnotherAdminExists() {
        ProjectMember secondAdmin = ProjectMember.builder()
                .id(101L)
                .project(project)
                .userId(2L)
                .userEmail("co-admin@team.com")
                .projectRole(ProjectRole.ADMIN)
                .build();

        when(authorizationService.requireAdmin(10L, 1L)).thenReturn(adminMember);
        when(memberRepository.findByProjectIdAndUserId(10L, 1L)).thenReturn(Optional.of(adminMember));
        when(memberRepository.countByProjectIdAndProjectRole(10L, ProjectRole.ADMIN)).thenReturn(2L);
        when(authorizationService.requireProjectExists(10L)).thenReturn(project);
        when(memberRepository.findByProjectIdOrderByJoinedAtAsc(10L)).thenReturn(List.of(adminMember, secondAdmin));
        when(memberRepository.save(any(ProjectMember.class))).thenAnswer(inv -> inv.getArgument(0));

        ProjectMemberResponse updated = memberService.updateMemberRole(10L, 1L, ProjectRole.USER, adminActor);

        assertThat(updated.projectRole()).isEqualTo(ProjectRole.USER);
        assertThat(project.getAdminId()).isEqualTo(2L);
        verify(projectRepository).save(project);
    }

    @Test
    void removeMember_shouldBlockRemovingLastAdmin() {
        when(authorizationService.requireAdmin(10L, 1L)).thenReturn(adminMember);
        when(memberRepository.findByProjectIdAndUserId(10L, 1L)).thenReturn(Optional.of(adminMember));
        when(memberRepository.countByProjectIdAndProjectRole(10L, ProjectRole.ADMIN)).thenReturn(1L);

        assertThatThrownBy(() -> memberService.removeMember(10L, 1L, adminActor))
                .isInstanceOf(BusinessRuleException.class)
                .extracting(ex -> ((BusinessRuleException) ex).getStatus())
                .isEqualTo(HttpStatus.CONFLICT);
        verify(memberRepository, never()).delete(any());
    }

    @Test
    void leaveProject_shouldBlockSoleAdminFromLeaving() {
        when(authorizationService.requireMember(10L, 1L)).thenReturn(adminMember);
        when(memberRepository.countByProjectIdAndProjectRole(10L, ProjectRole.ADMIN)).thenReturn(1L);

        assertThatThrownBy(() -> memberService.leaveProject(10L, adminActor))
                .isInstanceOf(BusinessRuleException.class)
                .extracting(ex -> ((BusinessRuleException) ex).getStatus())
                .isEqualTo(HttpStatus.CONFLICT);
        verify(memberRepository, never()).delete(any());
    }
}
