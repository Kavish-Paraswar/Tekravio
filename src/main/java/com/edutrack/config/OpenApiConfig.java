package com.edutrack.config;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeIn;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeType;
import io.swagger.v3.oas.annotations.info.Contact;
import io.swagger.v3.oas.annotations.info.Info;
import io.swagger.v3.oas.annotations.info.License;
import io.swagger.v3.oas.annotations.security.SecurityScheme;
import io.swagger.v3.oas.annotations.servers.Server;
import org.springframework.context.annotation.Configuration;

@Configuration
@OpenAPIDefinition(
    info = @Info(
        title = "EduTrack API",
        version = "1.0",
        description = "Production-ready EdTech Learning Platform Backend API. " +
                      "Supports courses, modules, lessons, quizzes, enrollments, progress tracking, " +
                      "dashboards, reviews, PDF certificates, and JWT authentication.",
        contact = @Contact(
            name = "EduTrack Team",
            email = "support@edutrack.io"
        ),
        license = @License(name = "MIT License")
    ),
    servers = {
        @Server(url = "http://localhost:8080", description = "Local Development Server")
    }
)
@SecurityScheme(
    name = "bearerAuth",
    description = "JWT bearer token authentication. Use POST /api/auth/login to obtain a token.",
    scheme = "bearer",
    type = SecuritySchemeType.HTTP,
    bearerFormat = "JWT",
    in = SecuritySchemeIn.HEADER
)
public class OpenApiConfig {
}
