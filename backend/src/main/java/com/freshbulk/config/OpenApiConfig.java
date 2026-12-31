package com.freshbulk.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * OpenAPI / Swagger UI documentation configuration with JWT Bearer authentication support.
 */
@Configuration
public class OpenApiConfig {

    public static final String BEARER_AUTH_SCHEME = "bearerAuth";

    @Value("${app.version:1.0.0}")
    private String applicationVersion;

    @Bean
    public OpenAPI freshBulkOpenAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("FreshBulk Wholesale Vegetable Marketplace API")
                        .description("Phase 3 Authentication, Authorization, User Management, Profile, Address, and Notification REST APIs.")
                        .version(applicationVersion)
                        .contact(new Contact().name("FreshBulk Engineering")))
                .addSecurityItem(new SecurityRequirement().addList(BEARER_AUTH_SCHEME))
                .components(new Components()
                        .addSecuritySchemes(BEARER_AUTH_SCHEME, new SecurityScheme()
                                .name(BEARER_AUTH_SCHEME)
                                .type(SecurityScheme.Type.HTTP)
                                .scheme("bearer")
                                .bearerFormat("JWT")
                                .description("Enter your JWT access token returned by POST /api/v1/auth/login")));
    }
}
