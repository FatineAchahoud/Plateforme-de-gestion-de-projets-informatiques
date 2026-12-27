package com.team.collaboration.controller;

import com.team.collaboration.dto.HealthResponse;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class HealthController {

    @GetMapping("/api/collaboration/health")
    public HealthResponse health() {
        return new HealthResponse("collaboration-service", "UP");
    }
}
