package com.team.issue.controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.team.issue.dto.AssignIssueRequest;
import com.team.issue.dto.CreateIssueRequest;
import com.team.issue.dto.IssueHistoryResponse;
import com.team.issue.dto.IssueResponse;
import com.team.issue.dto.IssueStatsResponse;
import com.team.issue.dto.UpdateIssueRequest;
import com.team.issue.dto.UpdateStatusRequest;
import com.team.issue.entity.IssueCategory;
import com.team.issue.entity.IssuePriority;
import com.team.issue.entity.IssueStatus;
import com.team.issue.security.CurrentUserResolver;
import com.team.issue.service.IssueService;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;

/* Les endpoints REST des problèmes. Chaque requête identifie l'utilisateur (JWT ou X-User-Id). */
@RestController
@RequestMapping("/api/issues")
public class IssueController {

    private final IssueService issueService;
    private final CurrentUserResolver currentUserResolver;

    public IssueController(IssueService issueService, CurrentUserResolver currentUserResolver) {
        this.issueService = issueService;
        this.currentUserResolver = currentUserResolver;
    }

    /* Déclarer un problème */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public IssueResponse create(HttpServletRequest request, @Valid @RequestBody CreateIssueRequest body) {
        return issueService.create(currentUserResolver.resolve(request), body);
    }

    /* Lister les problèmes d'un projet, avec filtres et recherche (titre ou description) */
    @GetMapping
    public List<IssueResponse> list(HttpServletRequest request,
                                    @RequestParam Long projectId,
                                    @RequestParam(required = false) IssueStatus status,
                                    @RequestParam(required = false) IssuePriority priority,
                                    @RequestParam(required = false) IssueCategory category,
                                    @RequestParam(required = false) Long assigneeId,
                                    @RequestParam(required = false) String search) {
        return issueService.list(currentUserResolver.resolve(request), projectId,
                status, priority, category, assigneeId, search);
    }

    /* Compteurs par statut, priorité et catégorie (déclaré avant /{id} pour la lisibilité) */
    @GetMapping("/stats")
    public IssueStatsResponse stats(HttpServletRequest request, @RequestParam Long projectId) {
        return issueService.stats(currentUserResolver.resolve(request), projectId);
    }

    @GetMapping("/{id}")
    public IssueResponse get(HttpServletRequest request, @PathVariable Long id) {
        return issueService.get(currentUserResolver.resolve(request), id);
    }

    /* Modifier titre, description, catégorie, priorité */
    @PutMapping("/{id}")
    public IssueResponse update(HttpServletRequest request, @PathVariable Long id,
                                @Valid @RequestBody UpdateIssueRequest body) {
        return issueService.update(currentUserResolver.resolve(request), id, body);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(HttpServletRequest request, @PathVariable Long id) {
        issueService.delete(currentUserResolver.resolve(request), id);
    }

    /* Assigner ({"assigneeId": 3}) ou désassigner ({"assigneeId": null}) */
    @PutMapping("/{id}/assignee")
    public IssueResponse assign(HttpServletRequest request, @PathVariable Long id,
                                @RequestBody AssignIssueRequest body) {
        return issueService.assign(currentUserResolver.resolve(request), id, body);
    }

    @PutMapping("/{id}/status")
    public IssueResponse changeStatus(HttpServletRequest request, @PathVariable Long id,
                                      @Valid @RequestBody UpdateStatusRequest body) {
        return issueService.changeStatus(currentUserResolver.resolve(request), id, body.status());
    }

    @GetMapping("/{id}/history")
    public List<IssueHistoryResponse> history(HttpServletRequest request, @PathVariable Long id) {
        return issueService.history(currentUserResolver.resolve(request), id);
    }
}
