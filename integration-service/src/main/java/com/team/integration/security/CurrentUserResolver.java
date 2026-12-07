package com.team.integration.security;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import com.team.integration.exception.IntegrationException;

import jakarta.servlet.http.HttpServletRequest;

@Component
public class CurrentUserResolver {

    private final JwtService jwtService;
    private final boolean trustGatewayHeaders;

    public CurrentUserResolver(JwtService jwtService,
                               @Value("${app.security.trust-gateway-headers:true}") boolean trustGatewayHeaders) {
        this.jwtService = jwtService;
        this.trustGatewayHeaders = trustGatewayHeaders;
    }

    public CurrentUser resolve(HttpServletRequest request) {
        /* 1. Un JWT signé par auth-service : la source la plus sûre */
        String authorization = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (authorization != null && authorization.startsWith("Bearer ")) {
            Long userId = jwtService.extractUserId(authorization.substring(7).trim())
                    .orElseThrow(() -> new IntegrationException(HttpStatus.UNAUTHORIZED,
                            "Jeton de connexion invalide ou expiré"));
            return new CurrentUser(userId, authorization);
        }

        /* 2. Sinon, l'en-tête posé par la gateway (comme project-service) */
        if (trustGatewayHeaders) {
            String rawUserId = request.getHeader("X-User-Id");
            if (rawUserId != null && !rawUserId.isBlank()) {
                try {
                    return new CurrentUser(Long.parseLong(rawUserId.trim()), null);
                } catch (NumberFormatException e) {
                    throw new IntegrationException(HttpStatus.UNAUTHORIZED, "En-tête X-User-Id invalide");
                }
            }
        }

        throw new IntegrationException(HttpStatus.UNAUTHORIZED, "Utilisateur non authentifié");
    }
}