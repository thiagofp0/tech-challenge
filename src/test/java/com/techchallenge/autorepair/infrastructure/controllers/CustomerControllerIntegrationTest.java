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
 * Cliente de ponta a ponta (issue #18): API, Application e banco real (Testcontainers). O
 * token é simulado com {@code jwt()} do spring-security-test; a validação do JWT emitido
 * no login é testada em {@code ApiSecurityIntegrationTest}. Os nomes levam um prefixo
 * único e os CPFs são aleatórios, porque o banco é compartilhado entre os testes e as
 * gravações não são desfeitas.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(PostgresTestcontainersConfig.class)
class CustomerControllerIntegrationTest {

	private static final String PATH = "/customers";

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
	void shouldRegisterViewChangeSearchAndDeleteACustomer() throws Exception {
		String cpf = ServiceOrderTestFixtures.randomCpf();
		String formattedCpf = cpf.substring(0, 3) + "." + cpf.substring(3, 6) + "." + cpf.substring(6, 9) + "-"
				+ cpf.substring(9);
		String location = perform(post(PATH), details("Maria Silva", "CPF", formattedCpf))
			.andExpect(status().isCreated())
			.andExpect(header().string("Location", startsWith(PATH + "/")))
			.andExpect(jsonPath("$.name").value(prefix + "Maria Silva"))
			.andExpect(jsonPath("$.documentType").value("CPF"))
			.andExpect(jsonPath("$.documentNumber").value(cpf))
			.andExpect(jsonPath("$.email").value("Maria@exemplo.com"))
			.andExpect(jsonPath("$.phone").value("11987654321"))
			.andReturn()
			.getResponse()
			.getHeader("Location");

		mockMvc.perform(get(location).with(token()))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.documentNumber").value(cpf));

		String newCpf = ServiceOrderTestFixtures.randomCpf();
		perform(put(location), details("Maria Silva ME", "CPF", newCpf))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.name").value(prefix + "Maria Silva ME"))
			.andExpect(jsonPath("$.documentNumber").value(newCpf));

		mockMvc.perform(get(PATH).param("documentType", "CPF").param("documentNumber", newCpf).with(token()))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.items[*].name").value(contains(prefix + "Maria Silva ME")))
			.andExpect(jsonPath("$.totalItems").value(1));
		mockMvc.perform(get(PATH).param("documentType", "CPF").param("documentNumber", cpf).with(token()))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.totalItems").value(0));

		mockMvc.perform(delete(location).with(token())).andExpect(status().isNoContent());
		mockMvc.perform(get(location).with(token())).andExpect(status().isNotFound());
	}

	@Test
	void shouldSearchByNameWithPagination() throws Exception {
		register("Maria Souza");
		register("maria Alves");
		register("João Lima");

		mockMvc.perform(get(PATH).param("name", prefix + "MARIA").param("size", "1").param("page", "1").with(token()))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.items.length()").value(1))
			.andExpect(jsonPath("$.items[0].name").value(prefix + "Maria Souza"))
			.andExpect(jsonPath("$.totalItems").value(2))
			.andExpect(jsonPath("$.totalPages").value(2));
	}

	@Test
	void shouldNotDeleteACustomerWithAServiceOrder() throws Exception {
		String location = register("Maria");
		ServiceOrderTestFixtures.insertServiceOrder(jdbcClient, idOf(location));

		expectBusinessRuleViolation(mockMvc.perform(delete(location).with(token())),
				"Não é possível excluir o cliente porque ele tem OS associada.");
		mockMvc.perform(get(location).with(token())).andExpect(status().isOk());
	}

	@Test
	void shouldNotDeleteACustomerWithVehicles() throws Exception {
		String location = register("Maria");
		ServiceOrderTestFixtures.insertVehicle(jdbcClient, idOf(location));

		expectBusinessRuleViolation(mockMvc.perform(delete(location).with(token())),
				"Não é possível excluir o cliente porque ele tem veículos cadastrados. Exclua os veículos antes.");
	}

	@Test
	void shouldRequireAToken() throws Exception {
		mockMvc.perform(get(PATH))
			.andExpect(status().isUnauthorized())
			.andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON));
		mockMvc.perform(post(PATH).contentType(MediaType.APPLICATION_JSON)
			.content(details("Maria", "CPF", ServiceOrderTestFixtures.randomCpf())))
			.andExpect(status().isUnauthorized());
		mockMvc.perform(delete(PATH + "/" + UUID.randomUUID())).andExpect(status().isUnauthorized());
	}

	@Test
	void shouldListTheMissingFieldsOfTheBody() throws Exception {
		perform(post(PATH), "{\"name\": \" \", \"documentNumber\": \"\"}")
			.andExpect(status().isBadRequest())
			.andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
			.andExpect(jsonPath("$.title").value("Requisição inválida"))
			.andExpect(jsonPath("$.errors[*].field")
				.value(containsInAnyOrder("name", "documentType", "documentNumber", "email", "phone")));
	}

	@Test
	void shouldRejectInvalidDocumentEmailAndPhone() throws Exception {
		expectBusinessRuleViolation(perform(post(PATH), details("Maria", "CPF", "529.982.247-26")), "CPF inválido.");
		expectBusinessRuleViolation(perform(post(PATH), details("Maria", "CNPJ", "11.222.333/0001-82")),
				"CNPJ inválido.");
		expectBusinessRuleViolation(perform(post(PATH), """
				{"name": "Maria", "documentType": "CPF", "documentNumber": "%s", "email": "maria@", "phone": "11987654321"}
				""".formatted(ServiceOrderTestFixtures.randomCpf())), "E-mail inválido.");
		expectBusinessRuleViolation(perform(post(PATH), """
				{"name": "Maria", "documentType": "CPF", "documentNumber": "%s", "email": "maria@exemplo.com", "phone": "987654321"}
				""".formatted(ServiceOrderTestFixtures.randomCpf())),
				"Telefone inválido: informe o DDD e o número, como (11) 98765-4321.");
	}

	@Test
	void shouldRejectAnIncompleteOrInvalidDocumentInTheSearch() throws Exception {
		expectBusinessRuleViolation(mockMvc.perform(get(PATH).param("documentType", "CPF").with(token())),
				"O número do documento é obrigatório.");
		expectBusinessRuleViolation(
				mockMvc.perform(get(PATH).param("documentType", "CPF").param("documentNumber", "123").with(token())),
				"CPF inválido.");
		mockMvc.perform(get(PATH).param("documentType", "RG").with(token()))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.title").value("Parâmetro inválido"));
	}

	@Test
	void shouldNotRegisterTwoCustomersWithTheSameDocument() throws Exception {
		String cpf = ServiceOrderTestFixtures.randomCpf();
		perform(post(PATH), details("Maria", "CPF", cpf)).andExpect(status().isCreated());

		expectBusinessRuleViolation(perform(post(PATH), details("Outra", "CPF", cpf)),
				"Já existe um cliente com este CPF.");
	}

	@Test
	void shouldNotChangeTheDocumentToTheOneOfAnotherCustomer() throws Exception {
		String cpf = ServiceOrderTestFixtures.randomCpf();
		perform(post(PATH), details("Maria", "CPF", cpf)).andExpect(status().isCreated());
		String location = register("João");

		expectBusinessRuleViolation(perform(put(location), details("João", "CPF", cpf)),
				"Já existe um cliente com este CPF.");
	}

	@Test
	void shouldAnswerNotFoundForAnUnknownCustomer() throws Exception {
		String unknown = PATH + "/" + UUID.randomUUID();

		mockMvc.perform(get(unknown).with(token()))
			.andExpect(status().isNotFound())
			.andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
			.andExpect(jsonPath("$.detail").value("Cliente não encontrado."))
			.andExpect(jsonPath("$.instance").value(unknown));
		perform(put(unknown), details("Maria", "CPF", ServiceOrderTestFixtures.randomCpf()))
			.andExpect(status().isNotFound());
		mockMvc.perform(delete(unknown).with(token())).andExpect(status().isNotFound());
	}

	private String register(String name) throws Exception {
		return perform(post(PATH), details(name, "CPF", ServiceOrderTestFixtures.randomCpf()))
			.andExpect(status().isCreated())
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

	private String details(String name, String documentType, String documentNumber) {
		return """
				{"name": "%s", "documentType": "%s", "documentNumber": "%s",
				 "email": "Maria@Exemplo.com", "phone": "(11) 98765-4321"}
				""".formatted(prefix + name, documentType, documentNumber);
	}

	private static UUID idOf(String location) {
		return UUID.fromString(location.substring(location.lastIndexOf('/') + 1));
	}

	/** Token de um funcionário, simulado. */
	private static RequestPostProcessor token() {
		return jwt().jwt(token -> token.subject(UUID.randomUUID().toString())
			.claim("role", EmployeeRole.ATTENDANT.name()));
	}

}
