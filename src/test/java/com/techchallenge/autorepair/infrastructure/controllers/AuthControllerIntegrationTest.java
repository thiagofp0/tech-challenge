package com.techchallenge.autorepair.infrastructure.controllers;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import java.util.UUID;

import com.jayway.jsonpath.JsonPath;
import com.techchallenge.autorepair.core.domain.enums.EmployeeRole;
import com.techchallenge.autorepair.infrastructure.plugin.config.database.PostgresTestcontainersConfig;
import com.techchallenge.autorepair.infrastructure.plugin.config.security.JwtProperties;
import com.techchallenge.autorepair.infrastructure.plugin.repositories.SqlFiles;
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
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/**
 * Login do funcionário de ponta a ponta: endpoint público, banco real (Testcontainers)
 * e JWT assinado com a chave configurada (issue #15, ADR-0008).
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(PostgresTestcontainersConfig.class)
class AuthControllerIntegrationTest {

	private static final String INSERT_EMPLOYEE_SQL = SqlFiles.load(AuthControllerIntegrationTest.class,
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
	void shouldIssueTokenWithEmployeeIdAndRole(EmployeeRole role) throws Exception {
		String username = uniqueUsername();
		UUID id = insertEmployee(username, role, true);

		String body = login(username, PASSWORD)
			.andExpect(status().isOk())
			.andExpect(content().contentType(MediaType.APPLICATION_JSON))
			.andExpect(jsonPath("$.token_type").value("Bearer"))
			.andExpect(jsonPath("$.expires_in").value(jwtProperties.expiration().toSeconds()))
			.andReturn()
			.getResponse()
			.getContentAsString();

		Jwt jwt = decoder().decode(JsonPath.read(body, "$.access_token"));
		assertThat(jwt.getSubject()).isEqualTo(id.toString());
		assertThat(jwt.getClaimAsString("role")).isEqualTo(role.name());
		assertThat(jwt.getClaimAsString("username")).isEqualTo(username);
		assertThat(jwt.getClaimAsString("name")).isEqualTo("Funcionário de Teste");
		assertThat(Duration.between(jwt.getIssuedAt(), jwt.getExpiresAt())).isEqualTo(jwtProperties.expiration());
	}

	@Test
	void shouldRejectWrongPassword() throws Exception {
		String username = uniqueUsername();
		insertEmployee(username, EmployeeRole.MECHANIC, true);

		expectInvalidCredentials(login(username, "senha-errada"));
	}

	@Test
	void shouldRejectUnknownUsernameWithTheSameResponse() throws Exception {
		expectInvalidCredentials(login(uniqueUsername(), PASSWORD));
	}

	@Test
	void shouldRejectInactiveEmployeeWithTheSameResponse() throws Exception {
		String username = uniqueUsername();
		insertEmployee(username, EmployeeRole.ATTENDANT, false);

		expectInvalidCredentials(login(username, PASSWORD));
	}

	@Test
	void shouldRejectBlankCredentialsListingTheFields() throws Exception {
		mockMvc.perform(post("/auth/token").contentType(MediaType.APPLICATION_JSON)
				.content("{\"username\": \" \", \"password\": \"\"}"))
			.andExpect(status().isBadRequest())
			.andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
			.andExpect(jsonPath("$.title").value("Requisição inválida"))
			.andExpect(jsonPath("$.errors[*].field").value(containsInAnyOrder("username", "password")));
	}

	@Test
	void shouldStayPublicEvenWithAnInvalidBearerToken() throws Exception {
		String username = uniqueUsername();
		insertEmployee(username, EmployeeRole.ADMINISTRATOR, true);

		mockMvc.perform(post("/auth/token").header(HttpHeaders.AUTHORIZATION, "Bearer token-vencido")
				.contentType(MediaType.APPLICATION_JSON)
				.content(credentials(username, PASSWORD)))
			.andExpect(status().isOk());
	}

	private ResultActions login(String username, String password) throws Exception {
		return mockMvc.perform(post("/auth/token").contentType(MediaType.APPLICATION_JSON)
			.content(credentials(username, password)));
	}

	private static void expectInvalidCredentials(ResultActions result) throws Exception {
		result.andExpect(status().isUnauthorized())
			.andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
			.andExpect(jsonPath("$.title").value("Credenciais inválidas"))
			.andExpect(jsonPath("$.detail").value("Usuário ou senha inválidos."))
			.andExpect(jsonPath("$.instance").value("/auth/token"))
			.andExpect(jsonPath("$.access_token").doesNotExist());
	}

	private static String credentials(String username, String password) {
		return "{\"username\": \"" + username + "\", \"password\": \"" + password + "\"}";
	}

	private UUID insertEmployee(String username, EmployeeRole role, boolean active) {
		UUID id = UUID.randomUUID();
		jdbcClient.sql(INSERT_EMPLOYEE_SQL)
			.param("id", id)
			.param("username", username)
			.param("passwordHash", passwordEncoder.encode(PASSWORD))
			.param("name", "Funcionário de Teste")
			.param("role", role.name())
			.param("active", active)
			.update();
		return id;
	}

	/** Login único por teste: o banco do Testcontainers é compartilhado entre os testes. */
	private static String uniqueUsername() {
		return "func-" + UUID.randomUUID().toString().substring(0, 8);
	}

	private NimbusJwtDecoder decoder() {
		return NimbusJwtDecoder.withSecretKey(jwtProperties.secretKey()).macAlgorithm(MacAlgorithm.HS256).build();
	}

}
