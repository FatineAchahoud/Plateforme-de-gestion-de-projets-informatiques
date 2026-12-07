package com.team.integration.controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.team.integration.dto.BranchResponse;
import com.team.integration.dto.CommitResponse;
import com.team.integration.dto.CreateIssueRequest;
import com.team.integration.dto.IssueResponse;
import com.team.integration.security.CurrentUserResolver;
import com.team.integration.service.ProjectGithubService;

import jakarta.servlet.http.HttpServletRequest;

@RestController
@RequestMapping("/api/integration/projects/{projectId}/github")
public class ProjectGithubController {

    private final ProjectGithubService projectGithubService;
    private final CurrentUserResolver currentUserResolver;

    public ProjectGithubController(ProjectGithubService projectGithubService,
                                   CurrentUserResolver currentUserResolver) {
        this.projectGithubService = projectGithubService;
        this.currentUserResolver = currentUserResolver;
    }

    @GetMapping("/branches")
    public List<BranchResponse> branches(HttpServletRequest request, @PathVariable Long projectId) {
        return projectGithubService.listBranches(currentUserResolver.resolve(request), projectId);
    }

    /* ?branch=nom est optionnel : sans lui, GitHub prend la branche par défaut */
    @GetMapping("/commits")
    public List<CommitResponse> commits(HttpServletRequest request,
                                        @PathVariable Long projectId,
                                        @RequestParam(required = false) String branch) {
        return projectGithubService.listCommits(currentUserResolver.resolve(request), projectId, branch);
    }

    /* ?state=open (défaut), closed ou all */
    @GetMapping("/issues")
    public List<IssueResponse> issues(HttpServletRequest request,
                                      @PathVariable Long projectId,
                                      @RequestParam(required = false) String state) {
        return projectGithubService.listIssues(currentUserResolver.resolve(request), projectId, state);
    }

    @PostMapping("/issues")
    @ResponseStatus(HttpStatus.CREATED)
    public IssueResponse createIssue(HttpServletRequest request,
                                     @PathVariable Long projectId,
                                     @RequestBody CreateIssueRequest body) {
        return projectGithubService.createIssue(currentUserResolver.resolve(request), projectId, body);
    }
}