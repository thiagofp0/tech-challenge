package com.techchallenge.autorepair.infrastructure.controllers;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.notNullValue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;

import com.jayway.jsonpath.JsonPath;

import com.techchallenge.autorepair.core.domain.entities.ServiceOrder;
import com.techchallenge.autorepair.core.domain.entities.ServiceOrderTestBuilder;
import com.techchallenge.autorepair.core.domain.enums.EmployeeRole;
import com.techchallenge.autorepair.core.domain.enums.ServiceOrderStatus;
import com.techchallenge.autorepair.core.repositories.ServiceOrderRepository;
import com.techchallenge.autorepair.infrastructure.plugin.config.database.PostgresTestcontainersConfig;
import com.techchallenge.autorepair.infrastructure.plugin.repositories.ServiceOrderTestFixtures;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

/**
 * Consulta de andamento pelo cliente (ADR-0007, issue #37) de ponta a ponta: API pública
 * sem JWT, Application e banco real (Testcontainers). Cada teste cria o próprio cliente
 * (CPF aleatório) e veículo (placa aleatória), porque o banco é compartilhado entre os
 * testes.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(PostgresTestcontainersConfig.class)
class ServiceOrderTrackingControllerIntegrationTest {

	private static final String PATH = "/service-order-tracking";

	private static final String SAME_NOT_FOUND_MESSAGE = "Não encontramos um veículo com esta placa para este "
			+ "documento. Confira os dados informados.";

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private JdbcClient jdbcClient;

	@Autowired
	private ServiceOrderRepository serviceOrderRepository;

	private String cpf;
	private String plate;
	private UUID customerId;
	private UUID vehicleId;
	private UUID mechanicId;

	@BeforeEach
	void newCustomerAndVehicle() {
		cpf = ServiceOrderTestFixtures.randomCpf();
		plate = ServiceOrderTestFixtures.randomLicensePlate();
		customerId = ServiceOrderTestFixtures.insertCustomer(jdbcClient, cpf);
		vehicleId = ServiceOrderTestFixtures.insertVehicle(jdbcClient, customerId, plate);
		mechanicId = ServiceOrderTestFixtures.insertMechanic(jdbcClient);
	}

	@Test
	void shouldShowTheCustomerTheOrdersOfTheVehicleFromTheNewestWithoutAToken() throws Exception {
		// A OS entregue é de antes (data fixa do builder); a recebida é aberta agora, pela API
		ServiceOrder delivered = save(ServiceOrderTestBuilder.inStatus(ServiceOrderStatus.DELIVERED), customerId);
		String received = openNow(cpf);
		String formattedCpf = cpf.substring(0, 3) + "." + cpf.substring(3, 6) + "." + cpf.substring(6, 9) + "-"
				+ cpf.substring(9);

		check("CPF", formattedCpf, plate.substring(0, 3).toLowerCase() + "-" + plate.substring(3))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$", hasSize(2)))
			.andExpect(jsonPath("$[*].id").value(contains(received, delivered.getId().toString())))
			.andExpect(jsonPath("$[0].status").value("RECEIVED"))
			.andExpect(jsonPath("$[0].statusDescription").value(ServiceOrderStatus.RECEIVED.getDescription()))
			.andExpect(jsonPath("$[0].openedAt", notNullValue()))
			.andExpect(jsonPath("$[0].diagnosisStartedAt").doesNotExist())
			.andExpect(jsonPath("$[0].quote").doesNotExist())
			.andExpect(jsonPath("$[0].statusHistory[*].toStatus").value(contains("RECEIVED")))
			.andExpect(jsonPath("$[1].status").value("DELIVERED"))
			.andExpect(jsonPath("$[1].statusDescription").value(ServiceOrderStatus.DELIVERED.getDescription()))
			.andExpect(jsonPath("$[1].diagnosisStartedAt", notNullValue()))
			.andExpect(jsonPath("$[1].diagnosisFinishedAt", notNullValue()))
			.andExpect(jsonPath("$[1].executionStartedAt", notNullValue()))
			.andExpect(jsonPath("$[1].executionFinishedAt", notNullValue()))
			.andExpect(jsonPath("$[1].finishedAt", notNullValue()))
			.andExpect(jsonPath("$[1].deliveredAt", notNullValue()))
			.andExpect(jsonPath("$[1].quote.status").value("APPROVED"))
			.andExpect(jsonPath("$[1].quote.totalAmount.amount", notNullValue()))
			.andExpect(jsonPath("$[1].statusHistory[*].toStatus").value(contains("RECEIVED", "IN_DIAGNOSIS",
					"AWAITING_APPROVAL", "IN_PROGRESS", "FINISHED", "DELIVERED")))
			// Nada interno da oficina na visão do cliente
			.andExpect(jsonPath("$[1].mechanicId").doesNotExist())
			.andExpect(jsonPath("$[1].customerId").doesNotExist())
			.andExpect(jsonPath("$[1].vehicleId").doesNotExist())
			.andExpect(jsonPath("$[1].notes").doesNotExist())
			.andExpect(jsonPath("$[1].inventoryItems").doesNotExist())
			.andExpect(jsonPath("$[1].requestedRepairJobs").doesNotExist())
			.andExpect(jsonPath("$[1].statusHistory[1].changedBy").doesNotExist());
	}

	@Test
	void shouldShowAnEmptyListWhenTheCustomerVehicleHasNoOrder() throws Exception {
		check("CPF", cpf, plate).andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(0)));
	}

	@Test
	void shouldAnswerTheSameNotFoundForAnUnknownDocumentAnUnknownPlateOrAPlateOfAnotherCustomer() throws Exception {
		save(ServiceOrderTestBuilder.inStatus(ServiceOrderStatus.RECEIVED), customerId);
		String otherCpf = ServiceOrderTestFixtures.randomCpf();
		UUID otherCustomer = ServiceOrderTestFixtures.insertCustomer(jdbcClient, otherCpf);
		String otherPlate = ServiceOrderTestFixtures.randomLicensePlate();
		ServiceOrderTestFixtures.insertVehicle(jdbcClient, otherCustomer, otherPlate);

		String unknownDocument = expectSameNotFound(check("CPF", ServiceOrderTestFixtures.randomCpf(), plate));
		String unknownPlate = expectSameNotFound(check("CPF", cpf, ServiceOrderTestFixtures.randomLicensePlate()));
		String plateOfAnotherCustomer = expectSameNotFound(check("CPF", otherCpf, plate));
		String otherCustomersOwnPlate = expectSameNotFound(check("CPF", cpf, otherPlate));

		assertThat(unknownPlate).isEqualTo(unknownDocument);
		assertThat(plateOfAnotherCustomer).isEqualTo(unknownDocument);
		assertThat(otherCustomersOwnPlate).isEqualTo(unknownDocument);
	}

	@Test
	void shouldNotShowTheOrdersOfThePreviousOwnerAfterATransfer() throws Exception {
		ServiceOrder ofThePreviousOwner = save(ServiceOrderTestBuilder.inStatus(ServiceOrderStatus.DELIVERED),
				customerId);
		String newOwnerCpf = ServiceOrderTestFixtures.randomCpf();
		UUID newOwner = ServiceOrderTestFixtures.insertCustomer(jdbcClient, newOwnerCpf);
		mockMvc
			.perform(post("/vehicles/" + vehicleId + "/transfer").with(adminToken())
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"customerId\": \"%s\"}".formatted(newOwner)))
			.andExpect(status().isOk());

		check("CPF", newOwnerCpf, plate).andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(0)));
		String ofTheNewOwner = openNow(newOwnerCpf);
		check("CPF", newOwnerCpf, plate).andExpect(status().isOk())
			.andExpect(jsonPath("$[*].id").value(contains(ofTheNewOwner)));
		// O dono anterior não é mais dono do veículo, mas a OS dele continua sendo dele
		expectSameNotFound(check("CPF", cpf, plate));
		assertThat(ServiceOrderTestFixtures.serviceOrderCustomerId(jdbcClient, ofThePreviousOwner.getId()))
			.isEqualTo(customerId);
	}

	@Test
	void shouldRefuseAnInvalidDocumentOrPlate() throws Exception {
		check("CPF", "111.111.111-11", plate).andExpect(status().isUnprocessableContent())
			.andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON));
		check("CPF", cpf, "1234ABC").andExpect(status().isUnprocessableContent())
			.andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON));
	}

	@Test
	void shouldRefuseAMissingDocumentOrPlate() throws Exception {
		mockMvc.perform(post(PATH).contentType(MediaType.APPLICATION_JSON).content("{}"))
			.andExpect(status().isBadRequest())
			.andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
			.andExpect(jsonPath("$.errors[*].field").value(containsInAnyOrder("documentType",
					"documentNumber", "licensePlate")));
		check("PASSPORT", cpf, plate).andExpect(status().isBadRequest());
	}

	@Test
	void shouldNotBeHinderedByAnExpiredOrInvalidToken() throws Exception {
		mockMvc
			.perform(post(PATH).header(HttpHeaders.AUTHORIZATION, "Bearer token.invalido.vencido")
				.contentType(MediaType.APPLICATION_JSON)
				.content(body("CPF", cpf, plate)))
			.andExpect(status().isOk());
	}

	@Test
	void shouldKeepTheAdministrativeApisBehindTheToken() throws Exception {
		mockMvc.perform(get(PATH)).andExpect(status().isUnauthorized());
		mockMvc.perform(get("/service-orders")).andExpect(status().isUnauthorized());
		mockMvc.perform(post("/service-orders").contentType(MediaType.APPLICATION_JSON).content("{}"))
			.andExpect(status().isUnauthorized());
	}

	/** Grava uma OS inteira (com linhas, orçamento e histórico) do veículo do teste. */
	private ServiceOrder save(ServiceOrderTestBuilder builder, UUID servedCustomerId) {
		builder.id(UUID.randomUUID()).customerId(servedCustomerId).vehicleId(vehicleId).openedBy(mechanicId);
		if (builder.build().getMechanicId() != null) {
			builder.mechanicId(mechanicId);
		}
		builder.repairJobs().forEach(job -> ServiceOrderTestFixtures.insertRepairJob(jdbcClient, job.getRepairJobId()));
		builder.inventoryItems()
			.forEach(item -> ServiceOrderTestFixtures.insertInventoryItem(jdbcClient, item.getInventoryItemId()));
		return serviceOrderRepository.save(builder.build());
	}

	/** Abre uma OS do veículo do teste agora, pela API, como o atendente; devolve o id. */
	private String openNow(String customerCpf) throws Exception {
		UUID attendantId = ServiceOrderTestFixtures.insertAttendant(jdbcClient);
		String response = mockMvc
			.perform(post("/service-orders")
				.with(jwt().jwt(token -> token.subject(attendantId.toString())
					.claim("role", EmployeeRole.ATTENDANT.name())))
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"documentType": "CPF", "documentNumber": "%s", "licensePlate": "%s"}
						""".formatted(customerCpf, plate)))
			.andExpect(status().isCreated())
			.andReturn()
			.getResponse()
			.getContentAsString();
		return JsonPath.read(response, "$.id");
	}

	private ResultActions check(String documentType, String documentNumber, String licensePlate) throws Exception {
		return mockMvc.perform(post(PATH).contentType(MediaType.APPLICATION_JSON)
			.content(body(documentType, documentNumber, licensePlate)));
	}

	private static String body(String documentType, String documentNumber, String licensePlate) {
		return """
				{"documentType": "%s", "documentNumber": "%s", "licensePlate": "%s"}
				""".formatted(documentType, documentNumber, licensePlate);
	}

	/** Confere a resposta "não encontrado" e devolve o corpo, para comparar os casos. */
	private static String expectSameNotFound(ResultActions result) throws Exception {
		return result.andExpect(status().isNotFound())
			.andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
			.andExpect(jsonPath("$.detail").value(SAME_NOT_FOUND_MESSAGE))
			.andReturn()
			.getResponse()
			.getContentAsString();
	}

	private static RequestPostProcessor adminToken() {
		return jwt().jwt(token -> token.subject(UUID.randomUUID().toString())
			.claim("role", EmployeeRole.ADMINISTRATOR.name()));
	}

}
