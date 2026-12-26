package com.team.project.service;

import com.team.project.dto.CreateEmailInvitationRequest;
import com.team.project.dto.InvitationResponse;
import com.team.project.entity.*;
import com.team.project.exception.DuplicateResourceException;
import com.team.project.exception.InvalidInvitationException;
import com.team.project.exception.ProjectAccessDeniedException;
import com.team.project.repository.InvitationRepository;
import com.team.project.repository.ProjectMemberRepository;
import com.team.project.security.AuthenticatedUser;
import com.team.project.security.ProjectAuthorizationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class InvitationServiceTest {

    @Mock
    private InvitationRepository invitationRepository;

    @Mock
    private ProjectMemberRepository memberRepository;

    @Mock
    private ProjectAuthorizationService authorizationService;

    @InjectMocks
    private InvitationService invitationService;

    private Project project;
    private AuthenticatedUser admin;

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(invitationService, "defaultExpirationDays", 7);
        ReflectionTestUtils.setField(invitationService, "invitationBaseUrl", "http://localhost:8080/api/invitations/token");
        project = Project.builder().id(5L).name("Core Platform").adminId(1L).build();
        admin = new AuthenticatedUser(1L, "admin@team.com", "USER");
    }

    @Test
    void sendEmailInvitation_shouldNormalizeEmailAndGenerateToken() {
        when(authorizationService.requireAdmin(5L, 1L)).thenReturn(ProjectMember.builder().projectRole(ProjectRole.ADMIN).build());
        when(authorizationService.requireProjectExists(5L)).thenReturn(project);
        when(memberRepository.existsByProjectIdAndUserEmailIgnoreCase(5L, "nada@team.com")).thenReturn(false);
        when(invitationRepository.findByProjectIdAndStatusOrderByCreatedAtDesc(5L, InvitationStatus.PENDING)).thenReturn(List.of());
        when(invitationRepository.existsByProjectIdAndInvitedEmailIgnoreCaseAndStatus(5L, "nada@team.com", InvitationStatus.PENDING))
                .thenReturn(false);
        when(invitationRepository.save(any(Invitation.class))).thenAnswer(inv -> {
            Invitation saved = inv.getArgument(0);
            saved.setId(42L);
            return saved;
        });

        InvitationResponse response = invitationService.sendEmailInvitation(
                5L,
                new CreateEmailInvitationRequest("  Nada@Team.COM ", ProjectRole.USER, 5),
                admin
        );

        assertThat(response.invitedEmail()).isEqualTo("nada@team.com");
        assertThat(response.invitationToken()).isNotBlank();
        assertThat(response.inviteUrl()).contains(response.invitationToken());
        assertThat(response.type()).isEqualTo(InvitationType.EMAIL);
        assertThat(response.status()).isEqualTo(InvitationStatus.PENDING);
    }

    @Test
    void sendEmailInvitation_shouldRejectExistingMember() {
        when(authorizationService.requireAdmin(5L, 1L)).thenReturn(ProjectMember.builder().projectRole(ProjectRole.ADMIN).build());
        when(authorizationService.requireProjectExists(5L)).thenReturn(project);
        when(memberRepository.existsByProjectIdAndUserEmailIgnoreCase(5L, "member@team.com")).thenReturn(true);

        var req = new CreateEmailInvitationRequest("member@team.com", ProjectRole.USER, null);

        assertThatThrownBy(() -> invitationService.sendEmailInvitation(5L, req, admin))
                .isInstanceOf(DuplicateResourceException.class);
    }

    @Test
    void acceptByToken_shouldMarkExpiredAndThrowGone() {
        Invitation expired = Invitation.builder()
                .id(11L)
                .project(project)
                .invitedBy(1L)
                .invitedEmail("user@team.com")
                .invitationToken("expired-tok")
                .type(InvitationType.EMAIL)
                .proposedRole(ProjectRole.USER)
                .status(InvitationStatus.PENDING)
                .expirationDate(LocalDateTime.now().minusHours(2))
                .build();

        when(invitationRepository.findByInvitationToken("expired-tok")).thenReturn(Optional.of(expired));

        AuthenticatedUser invitee = new AuthenticatedUser(2L, "user@team.com", "USER");

        assertThatThrownBy(() -> invitationService.acceptByToken("expired-tok", invitee))
                .isInstanceOf(InvalidInvitationException.class)
                .extracting(ex -> ((InvalidInvitationException) ex).getStatus())
                .isEqualTo(HttpStatus.GONE);

        assertThat(expired.getStatus()).isEqualTo(InvitationStatus.EXPIRED);
        verify(invitationRepository).save(expired);
    }

    @Test
    void acceptByToken_shouldRejectDifferentEmailForTargetedInvite() {
        Invitation invite = Invitation.builder()
                .id(12L)
                .project(project)
                .invitedBy(1L)
                .invitedEmail("intended@team.com")
                .invitationToken("tok-123")
                .type(InvitationType.EMAIL)
                .proposedRole(ProjectRole.USER)
                .status(InvitationStatus.PENDING)
                .expirationDate(LocalDateTime.now().plusDays(3))
                .build();

        when(invitationRepository.findByInvitationToken("tok-123")).thenReturn(Optional.of(invite));

        AuthenticatedUser wrongUser = new AuthenticatedUser(9L, "other@team.com", "USER");

        assertThatThrownBy(() -> invitationService.acceptByToken("tok-123", wrongUser))
                .isInstanceOf(ProjectAccessDeniedException.class);
    }

    @Test
    void rejectByToken_shouldNotAllowRejectingLinkInvite() {
        Invitation linkInvite = Invitation.builder()
                .id(13L)
                .project(project)
                .invitedBy(1L)
                .invitationToken("link-tok")
                .type(InvitationType.LINK)
                .proposedRole(ProjectRole.USER)
                .status(InvitationStatus.PENDING)
                .expirationDate(LocalDateTime.now().plusDays(3))
                .build();

        when(invitationRepository.findByInvitationToken("link-tok")).thenReturn(Optional.of(linkInvite));

        AuthenticatedUser user = new AuthenticatedUser(3L, "user@team.com", "USER");

        assertThatThrownBy(() -> invitationService.rejectByToken("link-tok", user))
                .isInstanceOf(InvalidInvitationException.class)
                .extracting(ex -> ((InvalidInvitationException) ex).getStatus())
                .isEqualTo(HttpStatus.BAD_REQUEST);
    }
}
