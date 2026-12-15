package com.team.project.controller;

import com.team.project.dto.CreateTechStackRequest;
import com.team.project.dto.TechStackResponse;
import com.team.project.dto.UpdateProjectTechStacksRequest;
import com.team.project.entity.TechCategory;
import com.team.project.security.CurrentUserProvider;
import com.team.project.service.TechStackService;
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
@Tag(name = "Tech Stacks", description = "Browse/create tech stacks and manage project technology stacks")
public class TechStackController {

    private final TechStackService techStackService;
    private final CurrentUserProvider currentUserProvider;

    @GetMapping("/api/tech-stacks")
    @Operation(summary = "List tech stack catalog", description = "Supports optional category and keyword filtering.")
    public ResponseEntity<List<TechStackResponse>> listCatalog(
            @RequestParam(required = false) TechCategory category,
            @RequestParam(required = false) String search
    ) {
        return ResponseEntity.ok(techStackService.listCatalog(category, search));
    }

    @PostMapping("/api/tech-stacks")
    @Operation(summary = "Create a custom tech stack", description = "Adds a new technology to the shared catalog.")
    public ResponseEntity<TechStackResponse> createTechStack(@Valid @RequestBody CreateTechStackRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(techStackService.createTechStack(request));
    }

    @GetMapping("/api/projects/{projectId}/tech-stacks")
    @Operation(summary = "List tech stacks of a project", description = "Accessible to any member of the project.")
    public ResponseEntity<List<TechStackResponse>> listProjectStacks(@PathVariable Long projectId) {
        return ResponseEntity.ok(
                techStackService.listProjectTechStacks(projectId, currentUserProvider.getCurrentUser())
        );
    }

    @PutMapping("/api/projects/{projectId}/tech-stacks")
    @Operation(summary = "Replace all tech stacks of a project", description = "Restricted to project ADMINs.")
    public ResponseEntity<List<TechStackResponse>> replaceProjectStacks(
            @PathVariable Long projectId,
            @Valid @RequestBody UpdateProjectTechStacksRequest request
    ) {
        return ResponseEntity.ok(
                techStackService.replaceProjectTechStacks(
                        projectId, request.techStackIds(), currentUserProvider.getCurrentUser()
                )
        );
    }

    @PostMapping("/api/projects/{projectId}/tech-stacks/{stackId}")
    @Operation(summary = "Attach a tech stack to a project", description = "Restricted to project ADMINs.")
    public ResponseEntity<List<TechStackResponse>> attachStack(
            @PathVariable Long projectId,
            @PathVariable Long stackId
    ) {
        return ResponseEntity.ok(
                techStackService.attachTechStack(projectId, stackId, currentUserProvider.getCurrentUser())
        );
    }

    @DeleteMapping("/api/projects/{projectId}/tech-stacks/{stackId}")
    @Operation(summary = "Detach a tech stack from a project", description = "Restricted to project ADMINs.")
    public ResponseEntity<List<TechStackResponse>> detachStack(
            @PathVariable Long projectId,
            @PathVariable Long stackId
    ) {
        return ResponseEntity.ok(
                techStackService.detachTechStack(projectId, stackId, currentUserProvider.getCurrentUser())
        );
    }
}
