package com.team.project.controller;

import com.team.project.dto.ProjectStatsResponse;
import com.team.project.dto.ProjectSummaryResponse;
import com.team.project.security.CurrentUserProvider;
import com.team.project.service.ProjectIntegrationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/projects")
@RequiredArgsConstructor
@Tag(name = "Project Statistics", description = "Dashboard statistics and project summary endpoints")
public class ProjectStatsController {

    private final ProjectIntegrationService integrationService;
    private final CurrentUserProvider currentUserProvider;

    @GetMapping("/stats")
    @Operation(summary = "Get global project statistics for current user", description = "Returns totals by status, overdue count, role breakdown, and tech stack usage.")
    public ResponseEntity<ProjectStatsResponse> getMyStats() {
        Long userId = currentUserProvider.getCurrentUser().userId();
        return ResponseEntity.ok(integrationService.getUserStats(userId));
    }

    @GetMapping("/{projectId}/summary")
    @Operation(summary = "Get a concise project summary", description = "Accessible to any member of the project.")
    public ResponseEntity<ProjectSummaryResponse> getProjectSummary(@PathVariable Long projectId) {
        return ResponseEntity.ok(
                integrationService.getProjectSummaryForMember(projectId, currentUserProvider.getCurrentUser())
        );
    }
}
