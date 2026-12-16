package com.techchallenge.autorepair.infrastructure.controllers;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;

import com.techchallenge.autorepair.core.domain.enums.EmployeeRole;
import com.techchallenge.autorepair.infrastructure.plugin.config.database.PostgresTestcontainersConfig;
import com.techchallenge.autorepair.infrastructure.plugin.repositories.ServiceOrderTestFixtures;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

/**
 * Catálogo de serviços de ponta a ponta (issue #20): API, Application e banco real
 * (Testcontainers). O token é simulado com {@code jwt()} do spring-security-test, porque a
 * validação do JWT emitido no login entra na issue #16. Os nomes levam um prefixo único,
 * porque o banco é compartilhado entre os testes e as gravações não são desfeitas.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(PostgresTestcontainersConfig.class)
class RepairJobControllerIntegrationTest {

	private static final String PATH = "/repair-jobs";

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private JdbcClient jdbcClient;

	private String prefix;

	@BeforeEach
	void uniquePrefix() {
		prefix = "it" + UUID.randomUUID().toString().substring(0, 8) + " ";
	}

	@Test
	void shouldRegisterViewChangeListAndDeleteARepairJob() throws Exception {
		String location = perform(post(PATH), details("Troca de óleo", "150.5"))
			.andExpect(status().isCreated())
			.andExpect(header().string("Location", startsWith(PATH + "/")))
			.andExpect(jsonPath("$.name").value(prefix + "Troca de óleo"))
			.andExpect(jsonPath("$.description").value("Serviço de teste"))
			.andExpect(jsonPath("$.price.amount").value(150.5))
			.andExpect(jsonPath("$.price.currency").value("BRL"))
			.andExpect(jsonPath("$.active").value(true))
			.andReturn()
			.getResponse()
			.getHeader("Location");

		mockMvc.perform(get(location).with(token()))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.name").value(prefix + "Troca de óleo"))
			.andExpect(jsonPath("$.active").value(true));

		perform(put(location), details("Troca de óleo sintético", "180"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.name").value(prefix + "Troca de óleo sintético"))
			.andExpect(jsonPath("$.price.amount").value(180))
			.andExpect(jsonPath("$.active").value(true));

		mockMvc.perform(get(PATH).param("name", prefix).with(token()))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.items[*].name").value(contains(prefix + "Troca de óleo sintético")))
			.andExpect(jsonPath("$.totalItems").value(1));

		mockMvc.perform(delete(location).with(token())).andExpect(status().isNoContent());
		mockMvc.perform(get(location).with(token())).andExpect(status().isNotFound());
	}

	@Test
	void shouldDeactivateARepairJobUsedInAServiceOrderAndActivateItAgain() throws Exception {
		String location = register("Alinhamento");
		ServiceOrderTestFixtures.insertServiceOrderWithRepairJob(jdbcClient, idOf(location));

		mockMvc.perform(delete(location).with(token())).andExpect(status().isNoContent());
		mockMvc.perform(get(location).with(token()))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.active").value(false));

		mockMvc.perform(delete(location).with(token())).andExpect(status().isNoContent());
		mockMvc.perform(get(location).with(token())).andExpect(jsonPath("$.active").value(false));

		mockMvc.perform(post(location + "/activation").with(token()))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.name").value(prefix + "Alinhamento"))
			.andExpect(jsonPath("$.active").value(true));
		mockMvc.perform(post(location + "/activation").with(token()))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.active").value(true));
	}

	@Test
	void shouldListFilteringByNameAndSituationWithPagination() throws Exception {
		register("Troca de filtro");
		register("Troca de pastilhas");
		String balancing = register("Balanceamento");
		ServiceOrderTestFixtures.insertServiceOrderWithRepairJob(jdbcClient, idOf(balancing));
		mockMvc.perform(delete(balancing).with(token())).andExpect(status().isNoContent());

		mockMvc.perform(get(PATH).param("name", prefix + "TROCA").param("size", "1").param("page", "1").with(token()))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.items.length()").value(1))
			.andExpect(jsonPath("$.items[0].name").value(prefix + "Troca de pastilhas"))
			.andExpect(jsonPath("$.page").value(1))
			.andExpect(jsonPath("$.size").value(1))
			.andExpect(jsonPath("$.totalItems").value(2))
			.andExpect(jsonPath("$.totalPages").value(2));

		mockMvc.perform(get(PATH).param("name", prefix).param("active", "false").with(token()))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.items[*].name").value(contains(prefix + "Balanceamento")));
		mockMvc.perform(get(PATH).param("name", prefix).param("active", "true").with(token()))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.items[*].name")
				.value(contains(prefix + "Troca de filtro", prefix + "Troca de pastilhas")));
		mockMvc.perform(get(PATH).param("name", prefix).with(token()))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.totalItems").value(3));
	}

	@Test
	void shouldRequireAToken() throws Exception {
		mockMvc.perform(get(PATH))
			.andExpect(status().isUnauthorized())
			.andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON));
		mockMvc.perform(post(PATH).contentType(MediaType.APPLICATION_JSON).content(details("Alinhamento", "10")))
			.andExpect(status().isUnauthorized());
		mockMvc.perform(post(PATH + "/" + UUID.randomUUID() + "/activation")).andExpect(status().isUnauthorized());
	}

	@Test
	void shouldListTheInvalidFieldsOfTheBody() throws Exception {
		perform(post(PATH), "{\"name\": \" \", \"price\": -1}")
			.andExpect(status().isBadRequest())
			.andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
			.andExpect(jsonPath("$.title").value("Requisição inválida"))
			.andExpect(jsonPath("$.errors[*].field").value(containsInAnyOrder("name", "price")));
		perform(post(PATH), "{\"name\": \"Alinhamento\"}")
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.errors[*].field").value(containsInAnyOrder("price")));
	}

	@Test
	void shouldRejectInvalidListingParameters() throws Exception {
		mockMvc.perform(get(PATH).param("size", "101").with(token()))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.errors[*].field").value(containsInAnyOrder("size")));
		mockMvc.perform(get(PATH).param("active", "talvez").with(token()))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.title").value("Parâmetro inválido"));
		mockMvc.perform(get(PATH + "/nao-e-um-uuid").with(token())).andExpect(status().isBadRequest());
	}

	@Test
	void shouldAnswerNotFoundForAnUnknownRepairJob() throws Exception {
		String unknown = PATH + "/" + UUID.randomUUID();

		mockMvc.perform(get(unknown).with(token()))
			.andExpect(status().isNotFound())
			.andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
			.andExpect(jsonPath("$.detail").value("Serviço não encontrado."))
			.andExpect(jsonPath("$.instance").value(unknown));
		perform(put(unknown), details("Alinhamento", "10")).andExpect(status().isNotFound());
		mockMvc.perform(delete(unknown).with(token())).andExpect(status().isNotFound());
		mockMvc.perform(post(unknown + "/activation").with(token())).andExpect(status().isNotFound());
	}

	@Test
	void shouldNotRegisterTwoRepairJobsWithTheSameNameIgnoringCase() throws Exception {
		register("Troca de óleo");

		expectBusinessRuleViolation(perform(post(PATH), details("TROCA DE ÓLEO", "10")),
				"Já existe um serviço com o nome \"" + prefix + "TROCA DE ÓLEO\".");
	}

	@Test
	void shouldNotReuseTheNameOfAnInactiveRepairJob() throws Exception {
		String location = register("Alinhamento");
		ServiceOrderTestFixtures.insertServiceOrderWithRepairJob(jdbcClient, idOf(location));
		mockMvc.perform(delete(location).with(token())).andExpect(status().isNoContent());

		expectBusinessRuleViolation(perform(post(PATH), details("Alinhamento", "10")),
				"Já existe um serviço com o nome \"" + prefix + "Alinhamento\".");
	}

	@Test
	void shouldNotRenameARepairJobToTheNameOfAnother() throws Exception {
		register("Alinhamento");
		String location = register("Balanceamento");

		expectBusinessRuleViolation(perform(put(location), details("Alinhamento", "10")),
				"Já existe um serviço com o nome \"" + prefix + "Alinhamento\".");
	}

	private String register(String name) throws Exception {
		return perform(post(PATH), details(name, "10")).andExpect(status().isCreated())
			.andReturn()
			.getResponse()
			.getHeader("Location");
	}

	private ResultActions perform(MockHttpServletRequestBuilder request, String body) throws Exception {
		return mockMvc.perform(request.with(token()).contentType(MediaType.APPLICATION_JSON).content(body));
	}

	private static void expectBusinessRuleViolation(ResultActions result, String detail) throws Exception {
		result.andExpect(status().isUnprocessableContent())
			.andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
			.andExpect(jsonPath("$.title").value("Regra de negócio violada"))
			.andExpect(jsonPath("$.detail").value(detail));
	}

	private String details(String name, String price) {
		return """
				{"name": "%s", "description": "Serviço de teste", "price": %s}
				""".formatted(prefix + name, price);
	}

	private static UUID idOf(String location) {
		return UUID.fromString(location.substring(location.lastIndexOf('/') + 1));
	}

	/** Token de um funcionário, simulado (a validação do JWT real entra na issue #16). */
	private static RequestPostProcessor token() {
		return jwt().jwt(token -> token.subject(UUID.randomUUID().toString())
			.claim("role", EmployeeRole.ATTENDANT.name()));
	}

}
