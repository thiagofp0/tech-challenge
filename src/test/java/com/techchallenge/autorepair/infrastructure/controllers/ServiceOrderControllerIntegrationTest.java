package com.techchallenge.autorepair.infrastructure.controllers;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.notNullValue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;

import com.jayway.jsonpath.JsonPath;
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
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

/**
 * Abertura da OS de ponta a ponta (issue #25): API, Application e banco real
 * (Testcontainers). O token é simulado com {@code jwt()} do spring-security-test. Cada
 * teste cria o próprio cliente (CPF aleatório) e veículo (placa aleatória), porque o banco
 * é compartilhado entre os testes e as gravações não são desfeitas.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(PostgresTestcontainersConfig.class)
class ServiceOrderControllerIntegrationTest {

	private static final String PATH = "/service-orders";

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private JdbcClient jdbcClient;

	private String cpf;
	private String plate;
	private UUID customerId;
	private UUID vehicleId;

	@BeforeEach
	void newCustomerAndVehicle() {
		cpf = ServiceOrderTestFixtures.randomCpf();
		plate = ServiceOrderTestFixtures.randomLicensePlate();
		customerId = ServiceOrderTestFixtures.insertCustomer(jdbcClient, cpf);
		vehicleId = ServiceOrderTestFixtures.insertVehicle(jdbcClient, customerId, plate);
	}

	@Test
	void shouldOpenTheServiceOrderAsReceivedIdentifyingTheCustomerByTheDocument() throws Exception {
		String formattedCpf = cpf.substring(0, 3) + "." + cpf.substring(3, 6) + "." + cpf.substring(6, 9) + "-"
				+ cpf.substring(9);
		String hyphenatedPlate = plate.substring(0, 3).toLowerCase() + "-" + plate.substring(3);

		MockHttpServletResponse response = open(opening("CPF", formattedCpf, hyphenatedPlate, "  Barulho ao frear  "))
			.andExpect(status().isCreated())
			.andExpect(jsonPath("$.id", notNullValue()))
			.andExpect(jsonPath("$.customerId").value(customerId.toString()))
			.andExpect(jsonPath("$.vehicleId").value(vehicleId.toString()))
			.andExpect(jsonPath("$.status").value("RECEIVED"))
			.andExpect(jsonPath("$.notes").value("Barulho ao frear"))
			.andExpect(jsonPath("$.openedAt", notNullValue()))
			.andReturn()
			.getResponse();

		String id = JsonPath.read(response.getContentAsString(), "$.id");
		assertThat(response.getHeader("Location")).isEqualTo(PATH + "/" + id);
	}

	@Test
	void shouldNotOpenServiceOrderWhenCustomerIsNotRegistered() throws Exception {
		open(opening("CPF", ServiceOrderTestFixtures.randomCpf(), plate, null))
			.andExpect(status().isNotFound())
			.andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
			.andExpect(jsonPath("$.detail").value("Cliente não encontrado. Cadastre o cliente antes de abrir a OS."))
			.andExpect(jsonPath("$.instance").value(PATH));
	}

	@Test
	void shouldNotOpenServiceOrderWhenVehicleIsNotRegistered() throws Exception {
		open(opening("CPF", cpf, ServiceOrderTestFixtures.randomLicensePlate(), null))
			.andExpect(status().isNotFound())
			.andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
			.andExpect(jsonPath("$.detail").value("Veículo não encontrado. Cadastre o veículo antes de abrir a OS."));
	}

	@Test
	void shouldNotOpenServiceOrderWhenVehicleBelongsToAnotherCustomer() throws Exception {
		String otherCpf = ServiceOrderTestFixtures.randomCpf();
		ServiceOrderTestFixtures.insertCustomer(jdbcClient, otherCpf);

		expectBusinessRuleViolation(open(opening("CPF", otherCpf, plate, null)),
				"O veículo com esta placa pertence a outro cliente. Faça a transferência do veículo antes de abrir a OS.");
	}

	@Test
	void shouldNotOpenServiceOrderWhenVehicleAlreadyHasAnOpenOne() throws Exception {
		open(opening("CPF", cpf, plate, null)).andExpect(status().isCreated());

		expectBusinessRuleViolation(open(opening("CPF", cpf, plate, null)), "O veículo já tem uma OS em aberto.");
	}

	@Test
	void shouldRejectAnInvalidDocumentOrPlate() throws Exception {
		expectBusinessRuleViolation(open(opening("CPF", "11111111111", plate, null)), "CPF inválido.");
		expectBusinessRuleViolation(open(opening("CPF", cpf, "AB12345", null)),
				"Placa inválida: use o padrão ABC1234 ou o Mercosul ABC1D23.");
	}

	@Test
	void shouldListTheMissingFieldsOfTheBody() throws Exception {
		open("{\"documentNumber\": \" \", \"notes\": \"%s\"}".formatted("n".repeat(2001)))
			.andExpect(status().isBadRequest())
			.andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
			.andExpect(jsonPath("$.title").value("Requisição inválida"))
			.andExpect(jsonPath("$.errors[*].field")
				.value(containsInAnyOrder("documentType", "documentNumber", "licensePlate", "notes")));
	}

	@Test
	void shouldRequireAToken() throws Exception {
		mockMvc
			.perform(post(PATH).contentType(MediaType.APPLICATION_JSON).content(opening("CPF", cpf, plate, null)))
			.andExpect(status().isUnauthorized())
			.andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON));
	}

	private ResultActions open(String body) throws Exception {
		return mockMvc.perform(post(PATH).with(token()).contentType(MediaType.APPLICATION_JSON).content(body));
	}

	private static void expectBusinessRuleViolation(ResultActions result, String detail) throws Exception {
		result.andExpect(status().isUnprocessableContent())
			.andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
			.andExpect(jsonPath("$.title").value("Regra de negócio violada"))
			.andExpect(jsonPath("$.detail").value(detail));
	}

	private static String opening(String documentType, String documentNumber, String licensePlate, String notes) {
		return """
				{"documentType": "%s", "documentNumber": "%s", "licensePlate": "%s", "notes": %s}
				""".formatted(documentType, documentNumber, licensePlate,
				notes == null ? "null" : "\"" + notes + "\"");
	}

	/** Token de um atendente, simulado. */
	private static RequestPostProcessor token() {
		return jwt().jwt(token -> token.subject(UUID.randomUUID().toString())
			.claim("role", EmployeeRole.ATTENDANT.name()));
	}

}
