package com.team.project.controller;

import com.team.project.dto.*;
import com.team.project.entity.InvitationStatus;
import com.team.project.security.CurrentUserProvider;
import com.team.project.service.InvitationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequiredArgsConstructor
@Tag(name = "Invitations", description = "Send email invitations, generate invite links, and accept or reject invitations")
public class InvitationController {

    private final InvitationService invitationService;
    private final CurrentUserProvider currentUserProvider;

    @PostMapping("/api/projects/{projectId}/invitations/email")
    @Operation(summary = "Invite a user by email", description = "Restricted to project ADMINs.")
    public ResponseEntity<InvitationResponse> sendEmailInvitation(
            @PathVariable Long projectId,
            @Valid @RequestBody CreateEmailInvitationRequest request
    ) {
        InvitationResponse created = invitationService.sendEmailInvitation(
                projectId, request, currentUserProvider.getCurrentUser()
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @PostMapping("/api/projects/{projectId}/invitations/link")
    @Operation(summary = "Generate a shareable invite link", description = "Restricted to project ADMINs.")
    public ResponseEntity<InvitationResponse> createLinkInvitation(
            @PathVariable Long projectId,
            @Valid @RequestBody(required = false) CreateLinkInvitationRequest request
    ) {
        InvitationResponse created = invitationService.createLinkInvitation(
                projectId, request, currentUserProvider.getCurrentUser()
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @GetMapping("/api/projects/{projectId}/invitations")
    @Operation(summary = "List invitations for a project", description = "Restricted to project ADMINs.")
    public ResponseEntity<List<InvitationResponse>> listProjectInvitations(
            @PathVariable Long projectId,
            @RequestParam(required = false) InvitationStatus status
    ) {
        return ResponseEntity.ok(
                invitationService.listProjectInvitations(projectId, status, currentUserProvider.getCurrentUser())
        );
    }

    @DeleteMapping("/api/projects/{projectId}/invitations/{invitationId}")
    @Operation(summary = "Cancel a pending invitation", description = "Restricted to project ADMINs.")
    public ResponseEntity<Void> cancelInvitation(
            @PathVariable Long projectId,
            @PathVariable Long invitationId
    ) {
        invitationService.cancelInvitation(projectId, invitationId, currentUserProvider.getCurrentUser());
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/api/invitations/my")
    @Operation(summary = "List my pending email invitations", description = "Matches invitations sent to the current user's email.")
    public ResponseEntity<List<InvitationResponse>> listMyInvitations() {
        return ResponseEntity.ok(invitationService.listMyPendingInvitations(currentUserProvider.getCurrentUser()));
    }

    @GetMapping("/api/invitations/token/{token}")
    @Operation(summary = "Preview an invitation by token", description = "Inspect project name, role, status, and expiration before responding.")
    public ResponseEntity<InvitationResponse> previewInvitation(@PathVariable String token) {
        return ResponseEntity.ok(invitationService.previewByToken(token));
    }

    @PostMapping("/api/invitations/token/{token}/accept")
    @Operation(summary = "Accept an invitation", description = "Joins the project atomically with the proposed project role.")
    public ResponseEntity<AcceptInvitationResponse> acceptInvitation(@PathVariable String token) {
        return ResponseEntity.ok(invitationService.acceptByToken(token, currentUserProvider.getCurrentUser()));
    }

    @PostMapping("/api/invitations/token/{token}/reject")
    @Operation(summary = "Reject an email invitation", description = "Marks a targeted email invitation as REJECTED.")
    public ResponseEntity<InvitationResponse> rejectInvitation(@PathVariable String token) {
        return ResponseEntity.ok(invitationService.rejectByToken(token, currentUserProvider.getCurrentUser()));
    }
}
