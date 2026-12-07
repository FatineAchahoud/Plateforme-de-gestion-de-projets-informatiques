package com.team.integration.controller;

import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.team.integration.dto.GithubRepositoriesResponse;
import com.team.integration.security.CurrentUserResolver;
import com.team.integration.service.GithubRepositoryService;

import jakarta.servlet.http.HttpServletRequest;

@RestController
@RequestMapping("/api/integration/github/repositories")
public class GithubRepositoryController {

    private final GithubRepositoryService githubRepositoryService;
    private final CurrentUserResolver currentUserResolver;

    public GithubRepositoryController(GithubRepositoryService githubRepositoryService,
                                      CurrentUserResolver currentUserResolver) {
        this.githubRepositoryService = githubRepositoryService;
        this.currentUserResolver = currentUserResolver;
    }

    @GetMapping
    public List<GithubRepositoriesResponse.Repository> list(HttpServletRequest request) {
        return githubRepositoryService.listRepositories(currentUserResolver.resolve(request).userId());
    }
}