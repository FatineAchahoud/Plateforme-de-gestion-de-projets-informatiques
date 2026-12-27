package com.team.dashboard.dto;

import java.util.List;

/* La page de projets renvoyée par project-service GET /api/projects?page=&size= */
public record ProjectPage(List<ProjectInfo> items, boolean hasNext) {
}
