package com.jeevsetu.config;

import org.springframework.context.annotation.Configuration;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeType;
import io.swagger.v3.oas.annotations.info.Info;
import io.swagger.v3.oas.annotations.info.License;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.security.SecurityScheme;

// API docs: Swagger UI at /swagger-ui.html, the OpenAPI JSON at /v3/api-docs.
// "Authorize" in Swagger UI takes the JWT from POST /api/auth/login.
@Configuration
@OpenAPIDefinition(
        info = @Info(
                title = "JeevSetu API",
                version = "1.0.0",
                description = "REST API of JeevSetu, an animal emergency SOS app: send an SOS, "
                        + "help a nearby animal, find vet clinics and helplines.",
                license = @License(name = "MIT", url = "https://opensource.org/licenses/MIT")),
        security = @SecurityRequirement(name = "bearerAuth"))
@SecurityScheme(
        name = "bearerAuth",
        type = SecuritySchemeType.HTTP,
        scheme = "bearer",
        bearerFormat = "JWT")
public class OpenApiConfig {
}
