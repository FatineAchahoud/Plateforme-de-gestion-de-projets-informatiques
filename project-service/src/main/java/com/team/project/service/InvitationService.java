package com.team.project.service;

import com.team.project.dto.*;
import com.team.project.entity.*;
import com.team.project.exception.*;
import com.team.project.repository.InvitationRepository;
import com.team.project.repository.ProjectMemberRepository;
import com.team.project.security.AuthenticatedUser;
import com.team.project.security.ProjectAuthorizationService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.List;

@Service
@RequiredArgsConstructor
public class InvitationService {

    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private final InvitationRepository invitationRepository;
    private final ProjectMemberRepository memberRepository;
    private final ProjectAuthorizationService authorizationService;

    @Value("${app.invitation.default-expiration-days:7}")
    private int defaultExpirationDays;

    @Value("${app.invitation.base-url:http://localhost:8080/api/invitations/token}")
    private String invitationBaseUrl;

    @Transactional
    public InvitationResponse sendEmailInvitation(
            Long projectId,
            CreateEmailInvitationRequest request,
            AuthenticatedUser currentUser
    ) {
        authorizationService.requireAdmin(projectId, currentUser.userId());
        Project project = authorizationService.requireProjectExists(projectId);

        String targetEmail = request.invitedEmail().trim().toLowerCase();

        if (memberRepository.existsByProjectIdAndUserEmailIgnoreCase(projectId, targetEmail)) {
            throw new DuplicateResourceException("A user with email '" + targetEmail + "' is already a member of this project");
        }

        // Expire any stale pending invitations for this project before checking duplicates
        refreshExpiredInvitations(invitationRepository.findByProjectIdAndStatusOrderByCreatedAtDesc(projectId, InvitationStatus.PENDING));

        if (invitationRepository.existsByProjectIdAndInvitedEmailIgnoreCaseAndStatus(
                projectId, targetEmail, InvitationStatus.PENDING
        )) {
            throw new DuplicateResourceException("A pending invitation already exists for '" + targetEmail + "' on this project");
        }

        int days = request.expiresInDays() != null ? request.expiresInDays() : defaultExpirationDays;
        Invitation saved = invitationRepository.save(Invitation.builder()
                .project(project)
                .invitedBy(currentUser.userId())
                .invitedEmail(targetEmail)
                .invitationToken(generateSecureToken())
                .type(InvitationType.EMAIL)
                .proposedRole(request.proposedRole() != null ? request.proposedRole() : ProjectRole.USER)
                .status(InvitationStatus.PENDING)
                .expirationDate(LocalDateTime.now().plusDays(days))
                .build());

        return InvitationResponse.fromEntity(saved, invitationBaseUrl);
    }

    @Transactional
    public InvitationResponse createLinkInvitation(
            Long projectId,
            CreateLinkInvitationRequest request,
            AuthenticatedUser currentUser
    ) {
        authorizationService.requireAdmin(projectId, currentUser.userId());
        Project project = authorizationService.requireProjectExists(projectId);

        int days = (request != null && request.expiresInDays() != null)
                ? request.expiresInDays()
                : defaultExpirationDays;
        ProjectRole role = (request != null && request.proposedRole() != null)
                ? request.proposedRole()
                : ProjectRole.USER;

        Invitation saved = invitationRepository.save(Invitation.builder()
                .project(project)
                .invitedBy(currentUser.userId())
                .invitedEmail(null)
                .invitationToken(generateSecureToken())
                .type(InvitationType.LINK)
                .proposedRole(role)
                .status(InvitationStatus.PENDING)
                .expirationDate(LocalDateTime.now().plusDays(days))
                .build());

        return InvitationResponse.fromEntity(saved, invitationBaseUrl);
    }

    @Transactional
    public List<InvitationResponse> listProjectInvitations(
            Long projectId,
            InvitationStatus statusFilter,
            AuthenticatedUser currentUser
    ) {
        authorizationService.requireAdmin(projectId, currentUser.userId());

        List<Invitation> allPending = invitationRepository
                .findByProjectIdAndStatusOrderByCreatedAtDesc(projectId, InvitationStatus.PENDING);
        refreshExpiredInvitations(allPending);

        List<Invitation> results = (statusFilter == null)
                ? invitationRepository.findByProjectIdOrderByCreatedAtDesc(projectId)
                : invitationRepository.findByProjectIdAndStatusOrderByCreatedAtDesc(projectId, statusFilter);

        return results.stream()
                .map(inv -> InvitationResponse.fromEntity(inv, invitationBaseUrl))
                .toList();
    }

    @Transactional
    public void cancelInvitation(Long projectId, Long invitationId, AuthenticatedUser currentUser) {
        authorizationService.requireAdmin(projectId, currentUser.userId());

        Invitation invitation = invitationRepository.findByIdAndProjectId(invitationId, projectId)
                .orElseThrow(() -> new ResourceNotFoundException("Invitation not found with id: " + invitationId));

        if (invitation.getStatus() != InvitationStatus.PENDING) {
            throw new InvalidInvitationException(
                    "Only pending invitations can be cancelled (current status: " + invitation.getStatus() + ")",
                    HttpStatus.CONFLICT
            );
        }

        invitation.setStatus(InvitationStatus.CANCELLED);
        invitation.setRespondedAt(LocalDateTime.now());
        invitationRepository.save(invitation);
    }

    @Transactional
    public List<InvitationResponse> listMyPendingInvitations(AuthenticatedUser currentUser) {
        String email = currentUser.normalizedEmail();
        if (email == null) {
            throw new BusinessRuleException("User email is required in authentication context to list pending invitations");
        }

        List<Invitation> pending = invitationRepository
                .findByInvitedEmailIgnoreCaseAndStatusOrderByCreatedAtDesc(email, InvitationStatus.PENDING);
        refreshExpiredInvitations(pending);

        return pending.stream()
                .filter(inv -> inv.getStatus() == InvitationStatus.PENDING)
                .map(inv -> InvitationResponse.fromEntity(inv, invitationBaseUrl))
                .toList();
    }

    @Transactional
    public InvitationResponse previewByToken(String token) {
        Invitation invitation = findByTokenOrThrow(token);
        if (invitation.getStatus() == InvitationStatus.PENDING && invitation.isExpired()) {
            invitation.setStatus(InvitationStatus.EXPIRED);
            invitationRepository.save(invitation);
        }
        return InvitationResponse.fromEntity(invitation, invitationBaseUrl);
    }

    @Transactional
    public AcceptInvitationResponse acceptByToken(String token, AuthenticatedUser currentUser) {
        Invitation invitation = findByTokenOrThrow(token);
        validatePendingAndUnexpired(invitation);

        if (invitation.getType() == InvitationType.EMAIL) {
            verifyEmailOwnership(invitation, currentUser);
        }

        Long projectId = invitation.getProject().getId();
        if (memberRepository.existsByProjectIdAndUserId(projectId, currentUser.userId())) {
            throw new DuplicateResourceException("You are already a member of project " + projectId);
        }

        String resolvedEmail = currentUser.normalizedEmail() != null
                ? currentUser.normalizedEmail()
                : invitation.getInvitedEmail();

        ProjectMember membership = memberRepository.save(ProjectMember.builder()
                .project(invitation.getProject())
                .userId(currentUser.userId())
                .userEmail(resolvedEmail)
                .projectRole(invitation.getProposedRole())
                .build());

        // Email invitations are single-use; shareable link invitations remain active until expiration/cancellation
        if (invitation.getType() == InvitationType.EMAIL) {
            invitation.setStatus(InvitationStatus.ACCEPTED);
            invitation.setRespondedAt(LocalDateTime.now());
            invitationRepository.save(invitation);
        }

        return new AcceptInvitationResponse(
                InvitationResponse.fromEntity(invitation, invitationBaseUrl),
                ProjectMemberResponse.fromEntity(membership)
        );
    }

    @Transactional
    public InvitationResponse rejectByToken(String token, AuthenticatedUser currentUser) {
        Invitation invitation = findByTokenOrThrow(token);
        validatePendingAndUnexpired(invitation);

        if (invitation.getType() == InvitationType.LINK) {
            throw new InvalidInvitationException("Shareable invite links cannot be rejected", HttpStatus.BAD_REQUEST);
        }

        verifyEmailOwnership(invitation, currentUser);

        invitation.setStatus(InvitationStatus.REJECTED);
        invitation.setRespondedAt(LocalDateTime.now());
        Invitation saved = invitationRepository.save(invitation);
        return InvitationResponse.fromEntity(saved, invitationBaseUrl);
    }

    private Invitation findByTokenOrThrow(String token) {
        return invitationRepository.findByInvitationToken(token)
                .orElseThrow(() -> new ResourceNotFoundException("Invitation token not found"));
    }

    private void validatePendingAndUnexpired(Invitation invitation) {
        if (invitation.getStatus() == InvitationStatus.EXPIRED
                || (invitation.getStatus() == InvitationStatus.PENDING && invitation.isExpired())) {
            if (invitation.getStatus() != InvitationStatus.EXPIRED) {
                invitation.setStatus(InvitationStatus.EXPIRED);
                invitationRepository.save(invitation);
            }
            throw new InvalidInvitationException("This invitation has expired", HttpStatus.GONE);
        }

        if (invitation.getStatus() != InvitationStatus.PENDING) {
            throw new InvalidInvitationException(
                    "This invitation is no longer active (status: " + invitation.getStatus() + ")",
                    HttpStatus.CONFLICT
            );
        }
    }

    private void verifyEmailOwnership(Invitation invitation, AuthenticatedUser currentUser) {
        String callerEmail = currentUser.normalizedEmail();
        if (callerEmail == null || !callerEmail.equalsIgnoreCase(invitation.getInvitedEmail())) {
            throw new ProjectAccessDeniedException("This invitation belongs to a different email address");
        }
    }

    private void refreshExpiredInvitations(List<Invitation> pendingList) {
        for (Invitation inv : pendingList) {
            if (inv.getStatus() == InvitationStatus.PENDING && inv.isExpired()) {
                inv.setStatus(InvitationStatus.EXPIRED);
                invitationRepository.save(inv);
            }
        }
    }

    private String generateSecureToken() {
        byte[] bytes = new byte[24];
        SECURE_RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}
