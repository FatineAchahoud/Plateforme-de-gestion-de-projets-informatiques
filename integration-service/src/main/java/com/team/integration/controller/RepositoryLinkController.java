package com.team.integration.controller;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.team.integration.dto.LinkRepositoryRequest;
import com.team.integration.dto.RepositoryLinkResponse;
import com.team.integration.security.CurrentUserResolver;
import com.team.integration.service.RepositoryLinkService;

import jakarta.servlet.http.HttpServletRequest;

@RestController
@RequestMapping("/api/integration/repository-links")
public class RepositoryLinkController {

    private final RepositoryLinkService repositoryLinkService;
    private final CurrentUserResolver currentUserResolver;

    public RepositoryLinkController(RepositoryLinkService repositoryLinkService,
                                    CurrentUserResolver currentUserResolver) {
        this.repositoryLinkService = repositoryLinkService;
        this.currentUserResolver = currentUserResolver;
    }

    @PostMapping
    public RepositoryLinkResponse link(HttpServletRequest request, @RequestBody LinkRepositoryRequest body) {
        return repositoryLinkService.link(currentUserResolver.resolve(request), body);
    }

    @GetMapping("/{projectId}")
    public RepositoryLinkResponse get(HttpServletRequest request, @PathVariable Long projectId) {
        return repositoryLinkService.getLink(currentUserResolver.resolve(request), projectId);
    }

    @DeleteMapping("/{projectId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void unlink(HttpServletRequest request, @PathVariable Long projectId) {
        repositoryLinkService.unlink(currentUserResolver.resolve(request), projectId);
    }
}