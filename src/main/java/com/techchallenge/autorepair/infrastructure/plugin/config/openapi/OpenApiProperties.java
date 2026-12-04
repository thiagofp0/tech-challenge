package com.techchallenge.autorepair.infrastructure.plugin.config.openapi;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Metadados da documentação OpenAPI. A versão vem do {@code pom.xml}, por filtragem
 * de recursos do Maven no {@code application.yaml}.
 */
@ConfigurationProperties(prefix = "app.openapi")
public record OpenApiProperties(String title, String description, String version) {
}
