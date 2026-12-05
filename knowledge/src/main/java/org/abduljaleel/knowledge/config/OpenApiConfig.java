package org.abduljaleel.knowledge.config;

import io.swagger.v3.oas.annotations.enums.SecuritySchemeType;
import io.swagger.v3.oas.annotations.security.SecurityScheme;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

@Configuration
@SecurityScheme(name = "bearerAuth", type = SecuritySchemeType.HTTP,
        scheme = "bearer", bearerFormat = "JWT")
public class OpenApiConfig {
    @Bean
    public OpenApiCustomizer optionalAuthenticationForReads() {
        return api -> api.getPaths().values().forEach(path -> {
            if (path.getGet() != null) {
                path.getGet().setSecurity(List.of(new SecurityRequirement().addList("bearerAuth"),
                        new SecurityRequirement()));
            }
        });
    }
}
