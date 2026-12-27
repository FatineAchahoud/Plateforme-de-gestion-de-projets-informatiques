package com.team.dashboard.security;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import com.team.dashboard.exception.DashboardException;

import jakarta.servlet.http.HttpServletRequest;

/*
 * Identifie l'utilisateur, comme dans integration-service :
 * 1. "Authorization: Bearer <JWT>" signé par auth-service ;
 * 2. sinon l'en-tête "X-User-Id" (envoyé par la gateway, et par le client desktop tant qu'il n'y a pas de login).
 */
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
        String authorization = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (authorization != null && authorization.startsWith("Bearer ")) {
            Long userId = jwtService.extractUserId(authorization.substring(7).trim())
                    .orElseThrow(() -> new DashboardException(HttpStatus.UNAUTHORIZED,
                            "Jeton de connexion invalide ou expiré"));
            return new CurrentUser(userId, authorization);
        }

        if (trustGatewayHeaders) {
            String rawUserId = request.getHeader("X-User-Id");
            if (rawUserId != null && !rawUserId.isBlank()) {
                try {
                    return new CurrentUser(Long.parseLong(rawUserId.trim()), null);
                } catch (NumberFormatException e) {
                    throw new DashboardException(HttpStatus.UNAUTHORIZED, "En-tête X-User-Id invalide");
                }
            }
        }

        throw new DashboardException(HttpStatus.UNAUTHORIZED, "Utilisateur non authentifié");
    }
}
