package com.techchallenge.autorepair.infrastructure.plugin.config.security;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;

import com.jayway.jsonpath.JsonPath;
import com.techchallenge.autorepair.core.domain.enums.EmployeeRole;
import com.techchallenge.autorepair.infrastructure.plugin.config.database.PostgresTestcontainersConfig;
import com.techchallenge.autorepair.infrastructure.plugin.repositories.SqlFiles;
import com.techchallenge.autorepair.infrastructure.plugin.security.AuthServiceImpl;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/**
 * Proteção das APIs administrativas com o JWT emitido no login, de ponta a ponta
 * (issue #16, ADR-0008): token real de {@code POST /auth/token}, banco real
 * (Testcontainers) e respostas 401 no formato ProblemDetail (ADR-0011).
 * <p>
 * Os tokens inválidos são montados aqui, com a chave de teste ou com outra, para cobrir
 * cada motivo de recusa: assinatura, emissor, validade e formato.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(PostgresTestcontainersConfig.class)
class ApiSecurityIntegrationTest {

	private static final String ADMIN_API_PATH = "/repair-jobs";
	private static final String INSERT_EMPLOYEE_SQL = SqlFiles.load(ApiSecurityIntegrationTest.class,
			"sql/insert_employee.sql");
	private static final String PASSWORD = "s3nha-do-funcionario";

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private JdbcClient jdbcClient;

	@Autowired
	private PasswordEncoder passwordEncoder;

	@Autowired
	private JwtProperties jwtProperties;

	@ParameterizedTest
	@EnumSource(EmployeeRole.class)
	void shouldAccessAnAdministrativeApiWithTheTokenIssuedAtLogin(EmployeeRole role) throws Exception {
		String accessToken = login(role);

		mockMvc.perform(get(ADMIN_API_PATH).header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken))
			.andExpect(status().isOk());
	}

	@Test
	void shouldRejectARequestWithoutToken() throws Exception {
		expectUnauthenticated(mockMvc.perform(get(ADMIN_API_PATH)));
	}

	@Test
	void shouldRejectAWriteWithoutToken() throws Exception {
		expectUnauthenticated(mockMvc.perform(post(ADMIN_API_PATH).contentType(MediaType.APPLICATION_JSON)
			.content("{}")));
	}

	@Test
	void shouldRejectAMalformedToken() throws Exception {
		expectUnauthenticated(withBearer("nao-e-um-jwt"));
	}

	@Test
	void shouldRejectATokenSignedWithAnotherKey() throws Exception {
		SecretKey otherKey = new SecretKeySpec(
				"outra-chave-que-nao-e-a-da-aplicacao-32b".getBytes(StandardCharsets.UTF_8), JwtProperties.ALGORITHM);
		Instant now = Instant.now();

		expectUnauthenticated(withBearer(sign(otherKey, AuthServiceImpl.ISSUER, now, now.plus(Duration.ofHours(1)))));
	}

	@Test
	void shouldRejectATokenFromAnotherIssuer() throws Exception {
		Instant now = Instant.now();

		expectUnauthenticated(withBearer(
				sign(jwtProperties.secretKey(), "outro-emissor", now, now.plus(Duration.ofHours(1)))));
	}

	@Test
	void shouldRejectAnExpiredToken() throws Exception {
		Instant issuedAt = Instant.now().minus(Duration.ofHours(2));

		expectUnauthenticated(withBearer(
				sign(jwtProperties.secretKey(), AuthServiceImpl.ISSUER, issuedAt, issuedAt.plus(Duration.ofHours(1)))));
	}

	@Test
	void shouldKeepTheOpenApiDocumentationPublic() throws Exception {
		mockMvc.perform(get("/v3/api-docs")).andExpect(status().isOk());
	}

	private ResultActions withBearer(String token) throws Exception {
		return mockMvc.perform(get(ADMIN_API_PATH).header(HttpHeaders.AUTHORIZATION, "Bearer " + token));
	}

	private static void expectUnauthenticated(ResultActions result) throws Exception {
		result.andExpect(status().isUnauthorized())
			.andExpect(header().string(HttpHeaders.WWW_AUTHENTICATE, "Bearer"))
			.andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
			.andExpect(jsonPath("$.status").value(401))
			.andExpect(jsonPath("$.title").value("Não autenticado"))
			.andExpect(jsonPath("$.detail").value("É preciso se autenticar para acessar este recurso."))
			.andExpect(jsonPath("$.instance").value(ADMIN_API_PATH));
	}

	/** Token com as mesmas claims do login, assinado com a chave e o emissor informados. */
	private static String sign(SecretKey key, String issuer, Instant issuedAt, Instant expiresAt) {
		JwtClaimsSet claims = JwtClaimsSet.builder()
			.issuer(issuer)
			.subject(UUID.randomUUID().toString())
			.issuedAt(issuedAt)
			.expiresAt(expiresAt)
			.claim(AuthServiceImpl.ROLE_CLAIM, EmployeeRole.ADMINISTRATOR.name())
			.build();
		JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
		return NimbusJwtEncoder.withSecretKey(key).build()
			.encode(JwtEncoderParameters.from(header, claims))
			.getTokenValue();
	}

	/** Cadastra um funcionário ativo (login único, o banco é compartilhado) e devolve o token do login. */
	private String login(EmployeeRole role) throws Exception {
		String username = "sec-" + UUID.randomUUID().toString().substring(0, 8);
		jdbcClient.sql(INSERT_EMPLOYEE_SQL)
			.param("id", UUID.randomUUID())
			.param("username", username)
			.param("passwordHash", passwordEncoder.encode(PASSWORD))
			.param("name", "Funcionário de Teste")
			.param("role", role.name())
			.param("active", true)
			.update();

		String body = mockMvc.perform(post("/auth/token").contentType(MediaType.APPLICATION_JSON)
				.content("{\"username\": \"" + username + "\", \"password\": \"" + PASSWORD + "\"}"))
			.andExpect(status().isOk())
			.andReturn()
			.getResponse()
			.getContentAsString();
		return JsonPath.read(body, "$.access_token");
	}

}
