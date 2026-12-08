package com.team.integration.controller;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.team.integration.dto.DeviceFlowPollResponse;
import com.team.integration.dto.DeviceFlowStartResponse;
import com.team.integration.dto.GithubStatusResponse;
import com.team.integration.dto.GithubUserResponse;
import com.team.integration.security.CurrentUserResolver;
import com.team.integration.service.GithubAuthService;

import jakarta.servlet.http.HttpServletRequest;

@RestController
@RequestMapping("/api/integration/github")
public class GithubAuthController {

    private final GithubAuthService githubAuthService;
    private final CurrentUserResolver currentUserResolver;

    public GithubAuthController(GithubAuthService githubAuthService, CurrentUserResolver currentUserResolver) {
        this.githubAuthService = githubAuthService;
        this.currentUserResolver = currentUserResolver;
    }

    @PostMapping("/device/start")
    public DeviceFlowStartResponse start(HttpServletRequest request) {
        return githubAuthService.startDeviceFlow(currentUserResolver.resolve(request).userId());
    }

    @PostMapping("/device/poll")
    public DeviceFlowPollResponse poll(HttpServletRequest request) {
        return githubAuthService.pollDeviceFlow(currentUserResolver.resolve(request).userId());
    }

    @GetMapping("/me")
    public GithubUserResponse me(HttpServletRequest request) {
        return githubAuthService.getConnectedUser(currentUserResolver.resolve(request).userId());
    }

    /* Pour l'écran JavaFX : afficher "Connecter GitHub" ou "Connecté en tant que ..." */
    @GetMapping("/status")
    public GithubStatusResponse status(HttpServletRequest request) {
        return githubAuthService.getStatus(currentUserResolver.resolve(request).userId());
    }

    @DeleteMapping("/account")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void disconnect(HttpServletRequest request) {
        githubAuthService.disconnect(currentUserResolver.resolve(request).userId());
    }
}