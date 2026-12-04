package com.techchallenge.autorepair.infrastructure.plugin.config.openapi;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Documentação OpenAPI (springdoc), servida em {@code /v3/api-docs} e {@code /swagger-ui.html}.
 * <p>
 * Declara o esquema Bearer JWT e o aplica a todas as operações, porque a maior parte da
 * API é administrativa (ADR-0008). Os endpoints públicos (login, consulta de status pelo
 * cliente, decisão do orçamento) retiram a exigência com {@code @SecurityRequirements()}
 * vazio no controller.
 */
@Configuration
@EnableConfigurationProperties(OpenApiProperties.class)
public class OpenApiConfig {

	/** Nome do esquema de segurança, para referenciar em {@code @SecurityRequirement(name = ...)}. */
	public static final String BEARER_JWT = "bearer-jwt";

	@Bean
	OpenAPI openApi(OpenApiProperties properties) {
		return new OpenAPI()
			.info(new Info()
				.title(properties.title())
				.description(properties.description())
				.version(properties.version()))
			.components(new Components()
				.addSecuritySchemes(BEARER_JWT, new SecurityScheme()
					.type(SecurityScheme.Type.HTTP)
					.scheme("bearer")
					.bearerFormat("JWT")
					.description("Token JWT emitido pelo endpoint de login.")))
			.addSecurityItem(new SecurityRequirement().addList(BEARER_JWT));
	}

}
