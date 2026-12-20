package com.techchallenge.autorepair.infrastructure.plugin.config.security;

import com.techchallenge.autorepair.infrastructure.controllers.QuoteDecisionController;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter.ReferrerPolicy;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;

/**
 * Libera as páginas de decisão do orçamento ({@code /quote-decisions/{token}}) sem JWT
 * (ADR-0010, ADR-0027): o cliente não tem login, e o token de decisão do link é a
 * credencial dele. Os erros de autenticação das APIs administrativas
 * ({@code ApiSecurityConfig}) não se aplicam aqui.
 * <p>
 * O token está na URL, então a página não o deixa escapar: {@code Referrer-Policy:
 * no-referrer} (nenhum outro site recebe a URL) e a política de cache padrão do Spring
 * Security ({@code no-store}). A Content-Security-Policy só permite o estilo embutido da
 * página e o envio do formulário para a própria aplicação.
 * <p>
 * Sem proteção CSRF: o formulário só funciona com o token secreto na URL, que um site de
 * terceiros não conhece.
 */
@Configuration
public class QuoteDecisionSecurityConfig {

	static final String CONTENT_SECURITY_POLICY = "default-src 'none'; style-src 'unsafe-inline'; "
			+ "form-action 'self'; base-uri 'none'; frame-ancestors 'none'";

	@Bean
	@Order(Ordered.HIGHEST_PRECEDENCE + 2)
	SecurityFilterChain quoteDecisionSecurityFilterChain(HttpSecurity http) throws Exception {
		return http
			.securityMatcher(PathPatternRequestMatcher.withDefaults().matcher(QuoteDecisionController.PATH))
			.authorizeHttpRequests(authorize -> authorize.anyRequest().permitAll())
			.sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
			.csrf(csrf -> csrf.disable())
			.headers(headers -> headers.referrerPolicy(referrer -> referrer.policy(ReferrerPolicy.NO_REFERRER))
				.contentSecurityPolicy(csp -> csp.policyDirectives(CONTENT_SECURITY_POLICY)))
			.build();
	}

}
