package com.team.project.controller;

import com.team.project.dto.AddMemberRequest;
import com.team.project.dto.ProjectMemberResponse;
import com.team.project.dto.UpdateMemberRoleRequest;
import com.team.project.security.CurrentUserProvider;
import com.team.project.service.ProjectMemberService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/projects/{projectId}/members")
@RequiredArgsConstructor
@Tag(name = "Project Members", description = "Manage team members and per-project roles (ADMIN / USER)")
public class ProjectMemberController {

    private final ProjectMemberService memberService;
    private final CurrentUserProvider currentUserProvider;

    @GetMapping
    @Operation(summary = "List project members", description = "Accessible to any member of the project.")
    public ResponseEntity<List<ProjectMemberResponse>> listMembers(@PathVariable Long projectId) {
        return ResponseEntity.ok(memberService.listMembers(projectId, currentUserProvider.getCurrentUser()));
    }

    @PostMapping
    @Operation(summary = "Add a member directly", description = "Restricted to project ADMINs.")
    public ResponseEntity<ProjectMemberResponse> addMember(
            @PathVariable Long projectId,
            @Valid @RequestBody AddMemberRequest request
    ) {
        ProjectMemberResponse added = memberService.addMember(projectId, request, currentUserProvider.getCurrentUser());
        return ResponseEntity.status(HttpStatus.CREATED).body(added);
    }

    @PatchMapping("/{userId}/role")
    @Operation(summary = "Change a member's project role", description = "Restricted to project ADMINs. Cannot demote the last ADMIN.")
    public ResponseEntity<ProjectMemberResponse> updateMemberRole(
            @PathVariable Long projectId,
            @PathVariable Long userId,
            @Valid @RequestBody UpdateMemberRoleRequest request
    ) {
        return ResponseEntity.ok(
                memberService.updateMemberRole(projectId, userId, request.projectRole(), currentUserProvider.getCurrentUser())
        );
    }

    @DeleteMapping("/{userId}")
    @Operation(summary = "Remove a member from the project", description = "Restricted to project ADMINs. Cannot remove the last ADMIN.")
    public ResponseEntity<Void> removeMember(
            @PathVariable Long projectId,
            @PathVariable Long userId
    ) {
        memberService.removeMember(projectId, userId, currentUserProvider.getCurrentUser());
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/leave")
    @Operation(summary = "Leave a project", description = "Allows the current user to leave. Blocked if they are the sole ADMIN.")
    public ResponseEntity<Void> leaveProject(@PathVariable Long projectId) {
        memberService.leaveProject(projectId, currentUserProvider.getCurrentUser());
        return ResponseEntity.noContent().build();
    }
}
