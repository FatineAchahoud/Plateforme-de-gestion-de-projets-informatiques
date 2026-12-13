package com.team.dashboard.controller;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.team.dashboard.dto.OverviewResponse;
import com.team.dashboard.dto.ProjectDashboardResponse;
import com.team.dashboard.security.CurrentUserResolver;
import com.team.dashboard.service.DashboardService;

import jakarta.servlet.http.HttpServletRequest;

/* Les deux endpoints du tableau de bord. L'identité (JWT ou X-User-Id) est transmise aux autres services. */
@RestController
@RequestMapping("/api/dashboard")
public class DashboardController {

    private final DashboardService dashboardService;
    private final CurrentUserResolver currentUserResolver;

    public DashboardController(DashboardService dashboardService, CurrentUserResolver currentUserResolver) {
        this.dashboardService = dashboardService;
        this.currentUserResolver = currentUserResolver;
    }

    /* Vue globale : tous mes projets */
    @GetMapping("/overview")
    public OverviewResponse overview(HttpServletRequest request) {
        return dashboardService.overview(currentUserResolver.resolve(request));
    }

    /* Un projet : tâches, progression, retards, problèmes ; détail par membre pour un ADMIN */
    @GetMapping("/projects/{projectId}")
    public ProjectDashboardResponse project(HttpServletRequest request, @PathVariable Long projectId) {
        return dashboardService.project(currentUserResolver.resolve(request), projectId);
    }
}
