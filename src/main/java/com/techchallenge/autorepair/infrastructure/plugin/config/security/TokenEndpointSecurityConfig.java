package com.techchallenge.autorepair.infrastructure.plugin.config.security;

import com.techchallenge.autorepair.infrastructure.controllers.AuthController;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;

/**
 * Libera o login ({@code POST /auth/token}) sem autenticação (ADR-0008).
 * <p>
 * É uma cadeia de filtros própria, como a do OpenAPI, para que a validação do JWT
 * das APIs administrativas ({@code ApiSecurityConfig}) não se aplique ao login: um cabeçalho
 * {@code Authorization} vencido não impede o funcionário de pedir um token novo.
 */
@Configuration
public class TokenEndpointSecurityConfig {

	@Bean
	@Order(Ordered.HIGHEST_PRECEDENCE + 1)
	SecurityFilterChain tokenEndpointSecurityFilterChain(HttpSecurity http) throws Exception {
		return http
			.securityMatcher(PathPatternRequestMatcher.withDefaults().matcher(HttpMethod.POST, AuthController.TOKEN_PATH))
			.authorizeHttpRequests(authorize -> authorize.anyRequest().permitAll())
			.sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
			.csrf(csrf -> csrf.disable())
			.build();
	}

}
