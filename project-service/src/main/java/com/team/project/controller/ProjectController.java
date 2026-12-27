package com.team.project.controller;

import com.team.project.dto.CreateProjectRequest;
import com.team.project.dto.PagedResult;
import com.team.project.dto.ProjectResponse;
import com.team.project.dto.UpdateProjectRequest;
import com.team.project.dto.UpdateProjectStatusRequest;
import com.team.project.entity.ProjectRole;
import com.team.project.entity.ProjectStatus;
import com.team.project.security.CurrentUserProvider;
import com.team.project.service.ProjectService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Set;

@RestController
@RequestMapping("/api/projects")
@RequiredArgsConstructor
@Tag(name = "Projects", description = "Create, search, update, and delete projects")
public class ProjectController {

    private static final Set<String> ALLOWED_SORT_FIELDS = Set.of(
            "createdAt", "updatedAt", "name", "deadline", "startDate", "status"
    );

    private final ProjectService projectService;
    private final CurrentUserProvider currentUserProvider;

    @PostMapping
    @Operation(summary = "Create a new project", description = "Creator automatically becomes a project ADMIN.")
    public ResponseEntity<ProjectResponse> createProject(@Valid @RequestBody CreateProjectRequest request) {
        ProjectResponse created = projectService.create(request, currentUserProvider.getCurrentUser());
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @GetMapping
    @Operation(summary = "List my projects", description = "Returns paginated projects the current user belongs to, with optional filters.")
    public ResponseEntity<PagedResult<ProjectResponse>> listProjects(
            @RequestParam(required = false) ProjectStatus status,
            @RequestParam(required = false) String search,
            @RequestParam(required = false) Long techStackId,
            @RequestParam(required = false) ProjectRole role,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "createdAt") String sortBy,
            @RequestParam(defaultValue = "desc") String direction
    ) {
        String safeSort = ALLOWED_SORT_FIELDS.contains(sortBy) ? sortBy : "createdAt";
        Sort.Direction sortDir = "asc".equalsIgnoreCase(direction) ? Sort.Direction.ASC : Sort.Direction.DESC;
        Pageable pageable = PageRequest.of(
                Math.max(page, 0),
                Math.min(Math.max(size, 1), 100),
                Sort.by(sortDir, safeSort)
        );

        PagedResult<ProjectResponse> result = projectService.searchUserProjects(
                currentUserProvider.getCurrentUser(),
                status,
                search,
                techStackId,
                role,
                pageable
        );
        return ResponseEntity.ok(result);
    }

    @GetMapping("/{projectId}")
    @Operation(summary = "Get project details", description = "Accessible to any member of the project.")
    public ResponseEntity<ProjectResponse> getProject(@PathVariable Long projectId) {
        return ResponseEntity.ok(projectService.getOne(projectId, currentUserProvider.getCurrentUser()));
    }

    @PutMapping("/{projectId}")
    @Operation(summary = "Update a project", description = "Restricted to project ADMINs.")
    public ResponseEntity<ProjectResponse> updateProject(
            @PathVariable Long projectId,
            @Valid @RequestBody UpdateProjectRequest request
    ) {
        return ResponseEntity.ok(projectService.update(projectId, request, currentUserProvider.getCurrentUser()));
    }

    @PatchMapping("/{projectId}/status")
    @Operation(summary = "Update project status", description = "Restricted to project ADMINs.")
    public ResponseEntity<ProjectResponse> updateProjectStatus(
            @PathVariable Long projectId,
            @Valid @RequestBody UpdateProjectStatusRequest request
    ) {
        return ResponseEntity.ok(
                projectService.updateStatus(projectId, request.status(), currentUserProvider.getCurrentUser())
        );
    }

    @DeleteMapping("/{projectId}")
    @Operation(summary = "Delete a project", description = "Restricted to project ADMINs. Removes memberships, invitations, and stack links.")
    public ResponseEntity<Void> deleteProject(@PathVariable Long projectId) {
        projectService.remove(projectId, currentUserProvider.getCurrentUser());
        return ResponseEntity.noContent().build();
    }
}
