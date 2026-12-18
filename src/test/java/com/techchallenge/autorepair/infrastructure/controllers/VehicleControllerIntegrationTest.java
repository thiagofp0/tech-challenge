package com.techchallenge.autorepair.infrastructure.controllers;

import static org.assertj.core.api.Assertions.assertThat;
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

import java.time.Year;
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
 * Veículo de ponta a ponta (issue #19): API, Application e banco real (Testcontainers). O
 * token é simulado com {@code jwt()} do spring-security-test. Cada teste cria os próprios
 * clientes e usa placas aleatórias, porque o banco é compartilhado entre os testes e as
 * gravações não são desfeitas.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(PostgresTestcontainersConfig.class)
class VehicleControllerIntegrationTest {

	private static final String PATH = "/vehicles";

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private JdbcClient jdbcClient;

	private UUID customerId;

	@BeforeEach
	void newCustomer() {
		customerId = ServiceOrderTestFixtures.insertCustomer(jdbcClient);
	}

	@Test
	void shouldRegisterIdentifyViewChangeAndDeleteAVehicle() throws Exception {
		String plate = ServiceOrderTestFixtures.randomLicensePlate();
		String hyphenated = plate.substring(0, 3).toLowerCase() + "-" + plate.substring(3);
		String location = perform(post(PATH), registration(customerId, hyphenated))
			.andExpect(status().isCreated())
			.andExpect(header().string("Location", startsWith(PATH + "/")))
			.andExpect(jsonPath("$.customerId").value(customerId.toString()))
			.andExpect(jsonPath("$.licensePlate").value(plate))
			.andExpect(jsonPath("$.brand").value("Fiat"))
			.andExpect(jsonPath("$.model").value("Argo"))
			.andExpect(jsonPath("$.modelYear").value(2022))
			.andReturn()
			.getResponse()
			.getHeader("Location");

		mockMvc.perform(get(location).with(token()))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.licensePlate").value(plate));

		mockMvc
			.perform(get(PATH).param("customerId", customerId.toString()).param("licensePlate", plate).with(token()))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.items[0].licensePlate").value(plate))
			.andExpect(jsonPath("$.totalItems").value(1));

		String mercosul = plate.substring(0, 4) + (char) ('A' + plate.charAt(4) - '0') + plate.substring(5);
		perform(put(location), details(mercosul, "Argo Drive", 2023))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.licensePlate").value(mercosul))
			.andExpect(jsonPath("$.model").value("Argo Drive"))
			.andExpect(jsonPath("$.modelYear").value(2023))
			.andExpect(jsonPath("$.customerId").value(customerId.toString()));

		mockMvc
			.perform(get(PATH).param("customerId", customerId.toString()).param("licensePlate", plate).with(token()))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.totalItems").value(0));

		mockMvc.perform(delete(location).with(token())).andExpect(status().isNoContent());
		mockMvc.perform(get(location).with(token())).andExpect(status().isNotFound());
	}

	@Test
	void shouldListTheVehiclesOfTheCustomer() throws Exception {
		register(customerId);
		register(customerId);
		register(ServiceOrderTestFixtures.insertCustomer(jdbcClient));

		mockMvc.perform(get(PATH).param("customerId", customerId.toString()).param("size", "1").with(token()))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.items.length()").value(1))
			.andExpect(jsonPath("$.totalItems").value(2))
			.andExpect(jsonPath("$.totalPages").value(2));
	}

	@Test
	void shouldNotIdentifyAPlateOfAnotherCustomer() throws Exception {
		String plate = ServiceOrderTestFixtures.randomLicensePlate();
		perform(post(PATH), registration(customerId, plate)).andExpect(status().isCreated());
		UUID otherCustomerId = ServiceOrderTestFixtures.insertCustomer(jdbcClient);

		mockMvc
			.perform(get(PATH).param("customerId", otherCustomerId.toString())
				.param("licensePlate", plate)
				.with(token()))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.totalItems").value(0));
	}

	@Test
	void shouldNotRegisterAPlateThatBelongsToAnotherCustomer() throws Exception {
		String plate = ServiceOrderTestFixtures.randomLicensePlate();
		perform(post(PATH), registration(customerId, plate)).andExpect(status().isCreated());

		expectBusinessRuleViolation(
				perform(post(PATH), registration(ServiceOrderTestFixtures.insertCustomer(jdbcClient), plate)),
				"Já existe um veículo com esta placa.");
	}

	@Test
	void shouldNotChangeThePlateToTheOneOfAnotherVehicle() throws Exception {
		String plate = ServiceOrderTestFixtures.randomLicensePlate();
		perform(post(PATH), registration(customerId, plate)).andExpect(status().isCreated());
		String location = register(customerId);

		expectBusinessRuleViolation(perform(put(location), details(plate, "Argo", 2022)),
				"Já existe um veículo com esta placa.");
	}

	@Test
	void shouldTransferTheVehicleToAnotherCustomerKeepingItsServiceOrders() throws Exception {
		String location = register(customerId);
		UUID serviceOrderId = ServiceOrderTestFixtures.insertServiceOrder(jdbcClient, customerId, idOf(location));
		UUID newOwnerId = ServiceOrderTestFixtures.insertCustomer(jdbcClient);

		perform(post(location + "/transfer"), transfer(newOwnerId))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.customerId").value(newOwnerId.toString()));

		mockMvc.perform(get(PATH).param("customerId", customerId.toString()).with(token()))
			.andExpect(jsonPath("$.totalItems").value(0));
		mockMvc.perform(get(PATH).param("customerId", newOwnerId.toString()).with(token()))
			.andExpect(jsonPath("$.totalItems").value(1));
		assertThat(ServiceOrderTestFixtures.serviceOrderCustomerId(jdbcClient, serviceOrderId)).isEqualTo(customerId);
	}

	@Test
	void shouldNotTransferToTheCurrentOwnerOrToAnUnknownCustomer() throws Exception {
		String location = register(customerId);

		expectBusinessRuleViolation(perform(post(location + "/transfer"), transfer(customerId)),
				"O veículo já pertence a este cliente.");
		perform(post(location + "/transfer"), transfer(UUID.randomUUID()))
			.andExpect(status().isNotFound())
			.andExpect(jsonPath("$.detail").value("Cliente não encontrado."));
		perform(post(location + "/transfer"), "{}")
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.errors[*].field").value(containsInAnyOrder("customerId")));
	}

	@Test
	void shouldNotDeleteAVehicleWithAServiceOrder() throws Exception {
		String location = register(customerId);
		ServiceOrderTestFixtures.insertServiceOrder(jdbcClient, customerId, idOf(location));

		expectBusinessRuleViolation(mockMvc.perform(delete(location).with(token())),
				"Não é possível excluir o veículo porque ele tem OS associada.");
		mockMvc.perform(get(location).with(token())).andExpect(status().isOk());
	}

	@Test
	void shouldNotRegisterForAnUnknownCustomer() throws Exception {
		perform(post(PATH), registration(UUID.randomUUID(), ServiceOrderTestFixtures.randomLicensePlate()))
			.andExpect(status().isNotFound())
			.andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
			.andExpect(jsonPath("$.detail").value("Cliente não encontrado."));
		mockMvc.perform(get(PATH).param("customerId", UUID.randomUUID().toString()).with(token()))
			.andExpect(status().isNotFound())
			.andExpect(jsonPath("$.detail").value("Cliente não encontrado."));
	}

	@Test
	void shouldRequireAToken() throws Exception {
		mockMvc.perform(get(PATH))
			.andExpect(status().isUnauthorized())
			.andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON));
		mockMvc.perform(post(PATH).contentType(MediaType.APPLICATION_JSON)
			.content(registration(customerId, ServiceOrderTestFixtures.randomLicensePlate())))
			.andExpect(status().isUnauthorized());
		mockMvc.perform(delete(PATH + "/" + UUID.randomUUID())).andExpect(status().isUnauthorized());
	}

	@Test
	void shouldListTheMissingFieldsOfTheBody() throws Exception {
		perform(post(PATH), "{\"licensePlate\": \" \", \"brand\": \"\"}")
			.andExpect(status().isBadRequest())
			.andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
			.andExpect(jsonPath("$.title").value("Requisição inválida"))
			.andExpect(jsonPath("$.errors[*].field")
				.value(containsInAnyOrder("customerId", "licensePlate", "brand", "model", "modelYear")));
	}

	@Test
	void shouldRejectAnInvalidPlateOrModelYear() throws Exception {
		expectBusinessRuleViolation(perform(post(PATH), registration(customerId, "AB12345")),
				"Placa inválida: use o padrão ABC1234 ou o Mercosul ABC1D23.");
		expectBusinessRuleViolation(perform(post(PATH), """
				{"customerId": "%s", "licensePlate": "%s", "brand": "Ford", "model": "T", "modelYear": 1899}
				""".formatted(customerId, ServiceOrderTestFixtures.randomLicensePlate())),
				"Ano do modelo inválido: informe um ano entre 1900 e " + (Year.now().getValue() + 1) + ".");
		expectBusinessRuleViolation(
				mockMvc.perform(get(PATH).param("licensePlate", "123").with(token())),
				"Placa inválida: use o padrão ABC1234 ou o Mercosul ABC1D23.");
	}

	@Test
	void shouldAnswerNotFoundForAnUnknownVehicle() throws Exception {
		String unknown = PATH + "/" + UUID.randomUUID();

		mockMvc.perform(get(unknown).with(token()))
			.andExpect(status().isNotFound())
			.andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
			.andExpect(jsonPath("$.detail").value("Veículo não encontrado."))
			.andExpect(jsonPath("$.instance").value(unknown));
		perform(put(unknown), details(ServiceOrderTestFixtures.randomLicensePlate(), "Argo", 2022))
			.andExpect(status().isNotFound());
		perform(post(unknown + "/transfer"), transfer(customerId)).andExpect(status().isNotFound());
		mockMvc.perform(delete(unknown).with(token())).andExpect(status().isNotFound());
	}

	private String register(UUID ownerId) throws Exception {
		return perform(post(PATH), registration(ownerId, ServiceOrderTestFixtures.randomLicensePlate()))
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

	private static String registration(UUID ownerId, String plate) {
		return """
				{"customerId": "%s", "licensePlate": "%s", "brand": " Fiat ", "model": "Argo", "modelYear": 2022}
				""".formatted(ownerId, plate);
	}

	private static String details(String plate, String model, int modelYear) {
		return """
				{"licensePlate": "%s", "brand": "Fiat", "model": "%s", "modelYear": %d}
				""".formatted(plate, model, modelYear);
	}

	private static String transfer(UUID newOwnerId) {
		return "{\"customerId\": \"%s\"}".formatted(newOwnerId);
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
