package com.techchallenge.autorepair.infrastructure.plugin.config.openapi;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;

/**
 * Libera a documentação OpenAPI sem autenticação (ADR-0008).
 * <p>
 * É uma cadeia de filtros própria, restrita aos caminhos do springdoc e avaliada antes
 * das demais, para não depender da cadeia das APIs administrativas.
 */
@Configuration
public class OpenApiSecurityConfig {

	private static final String[] OPENAPI_PATHS = {
		"/v3/api-docs", "/v3/api-docs/**", "/swagger-ui.html", "/swagger-ui/**"
	};

	@Bean
	@Order(Ordered.HIGHEST_PRECEDENCE)
	SecurityFilterChain openApiSecurityFilterChain(HttpSecurity http) throws Exception {
		return http
			.securityMatcher(OPENAPI_PATHS)
			.authorizeHttpRequests(authorize -> authorize.anyRequest().permitAll())
			.sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
			.csrf(csrf -> csrf.disable())
			.build();
	}

}
