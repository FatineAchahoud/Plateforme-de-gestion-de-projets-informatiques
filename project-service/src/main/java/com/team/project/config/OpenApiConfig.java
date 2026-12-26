package com.team.project.config;

import com.team.project.security.RequestAuthFilter;
import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    private static final String BEARER_AUTH = "bearerAuth";
    private static final String GATEWAY_USER_ID = "gatewayUserId";
    private static final String GATEWAY_USER_EMAIL = "gatewayUserEmail";

    @Bean
    public OpenAPI projectServiceOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("Project Service API")
                        .version("1.0.0")
                        .description("""
                                Microservice Gestion des Projets et des Équipes (Port 8082, PostgreSQL project_db).
                                
                                Authenticate using either:
                                - **Bearer JWT** (`Authorization: Bearer <token>`), OR
                                - **Gateway / Dev Headers** (`X-User-Id` + optional `X-User-Email` & `X-User-Role`).
                                """)
                        .contact(new Contact().name("Rabie — Project Service")))
                .components(new Components()
                        .addSecuritySchemes(BEARER_AUTH, new SecurityScheme()
                                .type(SecurityScheme.Type.HTTP)
                                .scheme("bearer")
                                .bearerFormat("JWT")
                                .description("JWT issued by auth-service"))
                        .addSecuritySchemes(GATEWAY_USER_ID, new SecurityScheme()
                                .type(SecurityScheme.Type.APIKEY)
                                .in(SecurityScheme.In.HEADER)
                                .name(RequestAuthFilter.HEADER_USER_ID)
                                .description("Numeric user ID forwarded by API Gateway (or used in local dev)"))
                        .addSecuritySchemes(GATEWAY_USER_EMAIL, new SecurityScheme()
                                .type(SecurityScheme.Type.APIKEY)
                                .in(SecurityScheme.In.HEADER)
                                .name(RequestAuthFilter.HEADER_USER_EMAIL)
                                .description("User email forwarded by API Gateway (required for email invitation endpoints)")))
                .addSecurityItem(new SecurityRequirement().addList(BEARER_AUTH))
                .addSecurityItem(new SecurityRequirement()
                        .addList(GATEWAY_USER_ID)
                        .addList(GATEWAY_USER_EMAIL));
    }
}
