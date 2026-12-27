package com.team.integration.security;

/* Qui appelle : son id, et son en-tête Authorization d'origine (null s'il est venu par X-User-Id) */
public record CurrentUser(Long userId, String authorization) {
}