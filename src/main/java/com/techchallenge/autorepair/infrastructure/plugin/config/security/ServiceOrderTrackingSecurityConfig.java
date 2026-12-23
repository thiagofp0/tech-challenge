package com.techchallenge.autorepair.infrastructure.plugin.config.security;

import com.techchallenge.autorepair.infrastructure.controllers.ServiceOrderTrackingController;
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
 * Libera a consulta de andamento pelo cliente ({@code POST /service-order-tracking}) sem
 * JWT (ADR-0007): o cliente não tem login, e o par documento + placa é a credencial dele.
 * <p>
 * É uma cadeia de filtros própria, como a do login, que casa só com o método e o caminho
 * exatos: as APIs administrativas ({@code ApiSecurityConfig}) continuam exigindo o token,
 * e um cabeçalho {@code Authorization} vencido não atrapalha o cliente. Sem proteção CSRF:
 * a API é stateless, sem cookie de sessão que um site de terceiros pudesse aproveitar.
 */
@Configuration
public class ServiceOrderTrackingSecurityConfig {

	@Bean
	@Order(Ordered.HIGHEST_PRECEDENCE + 3)
	SecurityFilterChain serviceOrderTrackingSecurityFilterChain(HttpSecurity http) throws Exception {
		return http
			.securityMatcher(
					PathPatternRequestMatcher.withDefaults().matcher(HttpMethod.POST, ServiceOrderTrackingController.PATH))
			.authorizeHttpRequests(authorize -> authorize.anyRequest().permitAll())
			.sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
			.csrf(csrf -> csrf.disable())
			.build();
	}

}
