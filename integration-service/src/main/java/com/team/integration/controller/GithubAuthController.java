package com.team.integration.controller;

import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import com.team.integration.dto.DeviceFlowPollResponse;
import com.team.integration.dto.DeviceFlowStartResponse;
import com.team.integration.service.GithubAuthService;
import org.springframework.web.bind.annotation.GetMapping;
import com.team.integration.dto.GithubUserResponse;

@RestController
@RequestMapping("/api/integration/github")
public class GithubAuthController {

    private final GithubAuthService githubAuthService;

    public GithubAuthController(GithubAuthService githubAuthService) {
        this.githubAuthService = githubAuthService;
    }

    // TEMPORAIRE : l'identité de l'utilisateur viendra du JWT
    @PostMapping("/device/start")
    public DeviceFlowStartResponse start(@RequestHeader("X-User-Id") Long userId) {
        return githubAuthService.startDeviceFlow(userId);
    }

    @PostMapping("/device/poll")
    public DeviceFlowPollResponse poll(@RequestHeader("X-User-Id") Long userId) {
        return githubAuthService.pollDeviceFlow(userId);
    }

    @GetMapping("/me")
    public GithubUserResponse me(@RequestHeader("X-User-Id") Long userId) {
        return githubAuthService.getConnectedUser(userId);
    }
}