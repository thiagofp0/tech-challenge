package com.techchallenge.autorepair.infrastructure.plugin.config.security;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.web.SecurityFilterChain;
import tools.jackson.databind.json.JsonMapper;

/**
 * Cadeia de filtros padrão da API, a das APIs administrativas: tudo o que não for atendido
 * por uma cadeia mais específica (a da documentação OpenAPI e a do login,
 * {@code TokenEndpointSecurityConfig}) exige um JWT válido emitido no login (ADR-0008).
 * <p>
 * Qualquer {@code SecurityFilterChain} declarado desliga a cadeia padrão do Spring Boot;
 * sem esta, os caminhos fora das cadeias específicas ficariam sem segurança nenhuma.
 * Os endpoints públicos que ainda virão (consulta de status pelo cliente e decisão do
 * orçamento) devem ganhar uma cadeia própria, como a do login, em vez de exceções aqui.
 * <p>
 * Token ausente, malformado, com assinatura ou emissor inválidos ou vencido responde 401,
 * e o 403 fica pronto para a autorização por papel; ambos no formato ProblemDetail (ADR-0011).
 */
@Configuration
public class ApiSecurityConfig {

	@Bean
	ProblemDetailSecurityHandler problemDetailSecurityHandler(JsonMapper jsonMapper) {
		return new ProblemDetailSecurityHandler(jsonMapper);
	}

	@Bean
	@Order(Ordered.LOWEST_PRECEDENCE)
	SecurityFilterChain apiSecurityFilterChain(HttpSecurity http, JwtDecoder jwtDecoder,
			JwtAuthenticationConverter jwtAuthenticationConverter,
			ProblemDetailSecurityHandler problemDetailSecurityHandler) throws Exception {
		return http
			.authorizeHttpRequests(authorize -> authorize.anyRequest().authenticated())
			.oauth2ResourceServer(resourceServer -> resourceServer
				.jwt(jwt -> jwt.decoder(jwtDecoder).jwtAuthenticationConverter(jwtAuthenticationConverter))
				.authenticationEntryPoint(problemDetailSecurityHandler)
				.accessDeniedHandler(problemDetailSecurityHandler))
			.sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
			.csrf(csrf -> csrf.disable())
			.exceptionHandling(exceptions -> exceptions
				.authenticationEntryPoint(problemDetailSecurityHandler)
				.accessDeniedHandler(problemDetailSecurityHandler))
			.build();
	}

}
