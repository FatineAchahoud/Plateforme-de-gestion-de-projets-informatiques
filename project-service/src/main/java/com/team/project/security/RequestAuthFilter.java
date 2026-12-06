package com.team.project.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;
import java.util.Optional;

@Slf4j
@Component
@RequiredArgsConstructor
public class RequestAuthFilter extends OncePerRequestFilter {

    public static final String HEADER_USER_ID = "X-User-Id";
    public static final String HEADER_USER_EMAIL = "X-User-Email";
    public static final String HEADER_USER_ROLE = "X-User-Role";

    private final JwtService jwtService;

    @Value("${app.security.trust-gateway-headers:true}")
    private boolean trustGatewayHeaders;

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {

        if (SecurityContextHolder.getContext().getAuthentication() == null) {
            extractAuthenticatedUser(request).ifPresent(user -> setAuthentication(user, request));
        }

        filterChain.doFilter(request, response);
    }

    private Optional<AuthenticatedUser> extractAuthenticatedUser(HttpServletRequest request) {
        String authHeader = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (authHeader != null && authHeader.startsWith("Bearer ")) {
            String token = authHeader.substring(7).trim();
            if (token.isEmpty()) {
                return Optional.empty();
            }
            return jwtService.parseToken(token);
        }

        if (trustGatewayHeaders) {
            return extractFromGatewayHeaders(request);
        }

        return Optional.empty();
    }

    private Optional<AuthenticatedUser> extractFromGatewayHeaders(HttpServletRequest request) {
        String rawUserId = request.getHeader(HEADER_USER_ID);
        if (rawUserId == null || rawUserId.isBlank()) {
            return Optional.empty();
        }
        try {
            Long userId = Long.parseLong(rawUserId.trim());
            String email = request.getHeader(HEADER_USER_EMAIL);
            String role = request.getHeader(HEADER_USER_ROLE);
            return Optional.of(new AuthenticatedUser(
                    userId,
                    email == null || email.isBlank() ? null : email.trim().toLowerCase(),
                    role == null || role.isBlank() ? "USER" : role.replace("ROLE_", "").trim().toUpperCase()
            ));
        } catch (NumberFormatException ex) {
            log.warn("Invalid {} header value: {}", HEADER_USER_ID, rawUserId);
            return Optional.empty();
        }
    }

    private void setAuthentication(AuthenticatedUser user, HttpServletRequest request) {
        var authority = new SimpleGrantedAuthority("ROLE_" + user.effectiveGlobalRole());
        var authentication = new UsernamePasswordAuthenticationToken(user, null, List.of(authority));
        authentication.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
        SecurityContextHolder.getContext().setAuthentication(authentication);
    }
}
