package com.team.collaboration.security;

import com.team.collaboration.client.TeamServices;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class ChatWebConfig implements WebMvcConfigurer, HandlerInterceptor {
    private final TeamServices team;

    public ChatWebConfig(TeamServices team) {
        this.team = team;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(this).addPathPatterns("/api/collaboration/**")
                .excludePathPatterns("/api/collaboration/health");
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        request.setAttribute("actor", team.authenticate(request.getHeader(HttpHeaders.AUTHORIZATION)));
        return true;
    }
}
