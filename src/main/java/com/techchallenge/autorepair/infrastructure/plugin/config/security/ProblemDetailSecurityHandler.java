package com.techchallenge.autorepair.infrastructure.plugin.config.security;

import java.io.IOException;
import java.net.URI;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.converter.json.JacksonJsonHttpMessageConverter;
import org.springframework.http.server.ServletServerHttpResponse;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.access.AccessDeniedHandler;
import tools.jackson.databind.json.JsonMapper;

/**
 * Responde 401 e 403 no mesmo formato {@link ProblemDetail} dos demais erros da API
 * (ADR-0011). Esses erros saem dos filtros do Spring Security, antes dos controllers,
 * e por isso não passam pelo {@code GlobalExceptionHandler}.
 * <p>
 * Também é o entry point de {@code oauth2ResourceServer(...)} em {@code ApiSecurityConfig},
 * para que um JWT inválido ou vencido responda no mesmo formato que a falta de token.
 */
public class ProblemDetailSecurityHandler implements AuthenticationEntryPoint, AccessDeniedHandler {

	private final JacksonJsonHttpMessageConverter converter;

	public ProblemDetailSecurityHandler(JsonMapper jsonMapper) {
		// O construtor com builder registra o mixin que achata as propriedades do ProblemDetail
		this.converter = new JacksonJsonHttpMessageConverter(jsonMapper.rebuild());
	}

	@Override
	public void commence(HttpServletRequest request, HttpServletResponse response,
			AuthenticationException authException) throws IOException {
		response.setHeader(HttpHeaders.WWW_AUTHENTICATE, "Bearer");
		write(request, response, HttpStatus.UNAUTHORIZED, "Não autenticado",
				"É preciso se autenticar para acessar este recurso.");
	}

	@Override
	public void handle(HttpServletRequest request, HttpServletResponse response,
			AccessDeniedException accessDeniedException) throws IOException {
		write(request, response, HttpStatus.FORBIDDEN, "Acesso negado",
				"Você não tem permissão para acessar este recurso.");
	}

	private void write(HttpServletRequest request, HttpServletResponse response, HttpStatus status, String title,
			String detail) throws IOException {
		ProblemDetail body = ProblemDetail.forStatusAndDetail(status, detail);
		body.setTitle(title);
		body.setInstance(URI.create(request.getRequestURI()));

		ServletServerHttpResponse output = new ServletServerHttpResponse(response);
		output.setStatusCode(status);
		converter.write(body, MediaType.APPLICATION_PROBLEM_JSON, output);
		output.flush();
	}

}
