package com.techchallenge.autorepair.infrastructure.plugin.config.security;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.InsufficientAuthenticationException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

class ProblemDetailSecurityHandlerTest {

	private final JsonMapper jsonMapper = JsonMapper.builder().build();

	private final ProblemDetailSecurityHandler handler = new ProblemDetailSecurityHandler(jsonMapper);

	private final MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/customers");

	private final MockHttpServletResponse response = new MockHttpServletResponse();

	@Test
	void unauthenticatedRequestGets401ProblemDetail() throws Exception {
		handler.commence(request, response, new InsufficientAuthenticationException("no token"));

		assertThat(response.getStatus()).isEqualTo(401);
		assertThat(response.getHeader(HttpHeaders.WWW_AUTHENTICATE)).isEqualTo("Bearer");
		assertThat(response.getContentType()).startsWith(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
		JsonNode body = body();
		assertThat(body.get("status").asInt()).isEqualTo(401);
		assertThat(body.get("title").asString()).isEqualTo("Não autenticado");
		assertThat(body.get("detail").asString()).isEqualTo("É preciso se autenticar para acessar este recurso.");
		assertThat(body.get("instance").asString()).isEqualTo("/api/customers");
		assertThat(body.has("properties")).isFalse();
	}

	@Test
	void forbiddenRequestGets403ProblemDetail() throws Exception {
		handler.handle(request, response, new AccessDeniedException("role"));

		assertThat(response.getStatus()).isEqualTo(403);
		assertThat(response.getContentType()).startsWith(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
		JsonNode body = body();
		assertThat(body.get("status").asInt()).isEqualTo(403);
		assertThat(body.get("title").asString()).isEqualTo("Acesso negado");
		assertThat(body.get("detail").asString()).isEqualTo("Você não tem permissão para acessar este recurso.");
	}

	private JsonNode body() throws Exception {
		return jsonMapper.readTree(response.getContentAsString(java.nio.charset.StandardCharsets.UTF_8));
	}

}
