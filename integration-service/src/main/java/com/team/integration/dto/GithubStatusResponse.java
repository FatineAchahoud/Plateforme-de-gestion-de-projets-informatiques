package com.team.integration.dto;

import java.time.Instant;

/* connected = un compte existe ET son refresh_token est encore valable */
public record GithubStatusResponse(boolean connected, String githubLogin, Instant reconnectBefore) {
}