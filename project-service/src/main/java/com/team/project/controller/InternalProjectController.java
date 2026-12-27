package com.team.project.controller;

import com.team.project.dto.ProjectAccessResponse;
import com.team.project.dto.ProjectExistsResponse;
import com.team.project.dto.ProjectStatsResponse;
import com.team.project.dto.ProjectSummaryResponse;
import com.team.project.service.ProjectIntegrationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/internal/projects")
@RequiredArgsConstructor
@Tag(name = "Internal Inter-Service API", description = "Endpoints designed for task, dashboard, issue, diagram, collaboration, and integration microservices")
public class InternalProjectController {

    private final ProjectIntegrationService integrationService;

    @GetMapping("/{projectId}/exists")
    @Operation(summary = "Check whether a project exists")
    public ResponseEntity<ProjectExistsResponse> checkExists(@PathVariable Long projectId) {
        return ResponseEntity.ok(integrationService.checkExists(projectId));
    }

    @GetMapping("/{projectId}/members/{userId}/access")
    @Operation(summary = "Check user membership and per-project role (ADMIN / USER)")
    public ResponseEntity<ProjectAccessResponse> checkAccess(
            @PathVariable Long projectId,
            @PathVariable Long userId
    ) {
        return ResponseEntity.ok(integrationService.checkAccess(projectId, userId));
    }

    @GetMapping("/{projectId}/member-ids")
    @Operation(summary = "List user IDs of all members in a project")
    public ResponseEntity<List<Long>> getMemberIds(@PathVariable Long projectId) {
        return ResponseEntity.ok(integrationService.getMemberIds(projectId));
    }

    @GetMapping("/user/{userId}/project-ids")
    @Operation(summary = "List all project IDs a user belongs to")
    public ResponseEntity<List<Long>> getUserProjectIds(@PathVariable Long userId) {
        return ResponseEntity.ok(integrationService.getUserProjectIds(userId));
    }

    @GetMapping("/{projectId}/summary")
    @Operation(summary = "Get project summary for dashboard aggregation")
    public ResponseEntity<ProjectSummaryResponse> getProjectSummary(@PathVariable Long projectId) {
        return ResponseEntity.ok(integrationService.getProjectSummaryInternal(projectId));
    }

    @GetMapping("/user/{userId}/stats")
    @Operation(summary = "Get global project stats for a user (dashboard-service)")
    public ResponseEntity<ProjectStatsResponse> getUserStats(@PathVariable Long userId) {
        return ResponseEntity.ok(integrationService.getUserStats(userId));
    }
}
