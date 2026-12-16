package com.techchallenge.autorepair.infrastructure.plugin.config.security;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import tools.jackson.databind.json.JsonMapper;

/**
 * Cadeia de filtros padrão da API: tudo o que não for atendido por uma cadeia mais
 * específica (a da documentação OpenAPI e a do login, {@code TokenEndpointSecurityConfig})
 * exige autenticação (ADR-0008).
 * <p>
 * Qualquer {@code SecurityFilterChain} declarado desliga a cadeia padrão do Spring Boot;
 * sem esta, os caminhos fora das cadeias específicas ficariam sem segurança nenhuma.
 * A validação do JWT entra aqui com {@code oauth2ResourceServer} (issue #16).
 * Os erros 401/403 saem no formato ProblemDetail (ADR-0011).
 */
@Configuration
public class ApiSecurityConfig {

	@Bean
	ProblemDetailSecurityHandler problemDetailSecurityHandler(JsonMapper jsonMapper) {
		return new ProblemDetailSecurityHandler(jsonMapper);
	}

	@Bean
	@Order(Ordered.LOWEST_PRECEDENCE)
	SecurityFilterChain apiSecurityFilterChain(HttpSecurity http,
			ProblemDetailSecurityHandler problemDetailSecurityHandler) throws Exception {
		return http
			.authorizeHttpRequests(authorize -> authorize.anyRequest().authenticated())
			.sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
			.csrf(csrf -> csrf.disable())
			.exceptionHandling(exceptions -> exceptions
				.authenticationEntryPoint(problemDetailSecurityHandler)
				.accessDeniedHandler(problemDetailSecurityHandler))
			.build();
	}

}
