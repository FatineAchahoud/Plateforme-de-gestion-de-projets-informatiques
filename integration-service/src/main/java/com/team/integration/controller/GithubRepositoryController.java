package com.team.integration.controller;

import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.team.integration.dto.GithubRepositoriesResponse;
import com.team.integration.service.GithubRepositoryService;

@RestController
@RequestMapping("/api/integration/github/repositories")
public class GithubRepositoryController {

    private final GithubRepositoryService githubRepositoryService;

    public GithubRepositoryController(GithubRepositoryService githubRepositoryService) {
        this.githubRepositoryService = githubRepositoryService;
    }

    @GetMapping
    public List<GithubRepositoriesResponse.Repository> list(@RequestHeader("X-User-Id") Long userId) {
        return githubRepositoryService.listRepositories(userId);
    }
}