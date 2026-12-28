package com.techchallenge.autorepair.infrastructure.controllers;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.greaterThanOrEqualTo;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.notNullValue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.jayway.jsonpath.JsonPath;
import com.techchallenge.autorepair.core.domain.entities.ServiceOrder;
import com.techchallenge.autorepair.core.domain.entities.ServiceOrderStatusChange;
import com.techchallenge.autorepair.core.domain.entities.ServiceOrderTestBuilder;
import com.techchallenge.autorepair.core.domain.enums.EmployeeRole;
import com.techchallenge.autorepair.core.domain.enums.ServiceOrderStatus;
import com.techchallenge.autorepair.core.domain.enums.UnitOfMeasure;
import com.techchallenge.autorepair.core.repositories.ServiceOrderRepository;
import com.techchallenge.autorepair.infrastructure.plugin.config.database.PostgresTestcontainersConfig;
import com.techchallenge.autorepair.infrastructure.plugin.repositories.ServiceOrderTestFixtures;
import com.techchallenge.autorepair.infrastructure.plugin.security.QuoteDecisionTokens;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.mail.MailSendException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

/**
 * Abertura da OS (issue #25), inclusão dos serviços (issue #27) e das peças (issue #28) e fim do diagnóstico com a
 * geração do orçamento (issue #29) de ponta a ponta: API, Application e banco real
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

	@Autowired
	private ServiceOrderRepository serviceOrderRepository;

	@Autowired
	private QuoteDecisionTokens decisionTokens;

	/** O provedor de e-mail é simulado: os testes conferem a mensagem entregue a ele. */
	@MockitoBean
	private JavaMailSender mailSender;

	private String cpf;
	private String plate;
	private UUID customerId;
	private UUID vehicleId;
	private UUID attendantId;

	@BeforeEach
	void newCustomerVehicleAndAttendant() {
		cpf = ServiceOrderTestFixtures.randomCpf();
		plate = ServiceOrderTestFixtures.randomLicensePlate();
		customerId = ServiceOrderTestFixtures.insertCustomer(jdbcClient, cpf);
		vehicleId = ServiceOrderTestFixtures.insertVehicle(jdbcClient, customerId, plate);
		attendantId = ServiceOrderTestFixtures.insertAttendant(jdbcClient);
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
			// O histórico começa com a abertura, feita pelo atendente do token (issue #35)
			.andExpect(jsonPath("$.statusHistory", hasSize(1)))
			.andExpect(jsonPath("$.statusHistory[0].fromStatus").doesNotExist())
			.andExpect(jsonPath("$.statusHistory[0].toStatus").value("RECEIVED"))
			.andExpect(jsonPath("$.statusHistory[0].changedBy").value(attendantId.toString()))
			.andExpect(jsonPath("$.statusHistory[0].changedAt", notNullValue()))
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

	/**
	 * Listagem e detalhe da OS (issue #36). Os filtros usam o cliente ou o veículo do teste,
	 * porque o banco tem as OS de todos os testes.
	 */
	@Nested
	class ListingAndDetails {

		private String secondPlate;
		private UUID mechanicId;
		private UUID oilChangeId;

		@BeforeEach
		void secondVehicleAndCatalog() {
			secondPlate = ServiceOrderTestFixtures.randomLicensePlate();
			ServiceOrderTestFixtures.insertVehicle(jdbcClient, customerId, secondPlate);
			mechanicId = ServiceOrderTestFixtures.insertMechanic(jdbcClient);
			oilChangeId = UUID.randomUUID();
			ServiceOrderTestFixtures.insertRepairJob(jdbcClient, oilChangeId);
		}

		@Test
		void shouldListTheQueueOfReceivedOrdersFromTheOldestToTheNewest() throws Exception {
			String first = openOrder(plate);
			String second = openOrder(secondPlate);

			list("status", "RECEIVED", "customerId", customerId.toString()).andExpect(status().isOk())
				.andExpect(jsonPath("$.items[*].id").value(contains(first, second)))
				.andExpect(jsonPath("$.items[0].status").value("RECEIVED"))
				.andExpect(jsonPath("$.items[0].customerId").value(customerId.toString()))
				.andExpect(jsonPath("$.items[0].customerName").value("Cliente de Teste"))
				.andExpect(jsonPath("$.items[0].vehicleId").value(vehicleId.toString()))
				.andExpect(jsonPath("$.items[0].licensePlate").value(plate))
				.andExpect(jsonPath("$.items[0].mechanicId").doesNotExist())
				.andExpect(jsonPath("$.items[0].openedAt", notNullValue()))
				.andExpect(jsonPath("$.items[0].quoteTotalAmount").doesNotExist())
				.andExpect(jsonPath("$.page").value(0))
				.andExpect(jsonPath("$.size").value(20))
				.andExpect(jsonPath("$.totalItems").value(2))
				.andExpect(jsonPath("$.totalPages").value(1));
		}

		@Test
		void shouldCombineSeveralStatusesAndFilterByVehicle() throws Exception {
			String received = openOrder(plate);
			String inDiagnosis = openOrder(secondPlate);
			mockMvc
				.perform(post(PATH + "/" + inDiagnosis + "/requested-repair-jobs").with(mechanicToken())
					.contentType(MediaType.APPLICATION_JSON)
					.content("{\"repairJobId\": \"%s\"}".formatted(oilChangeId)))
				.andExpect(status().isOk());

			list("status", "RECEIVED", "customerId", customerId.toString()).andExpect(status().isOk())
				.andExpect(jsonPath("$.items[*].id").value(contains(received)));
			list("status", "RECEIVED", "status", "IN_DIAGNOSIS", "customerId", customerId.toString())
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.items[*].id").value(contains(received, inDiagnosis)))
				.andExpect(jsonPath("$.items[1].mechanicId").value(mechanicId.toString()));
			list("vehicleId", vehicleId.toString()).andExpect(status().isOk())
				.andExpect(jsonPath("$.items[*].id").value(contains(received)));
		}

		@Test
		void shouldPageTheListing() throws Exception {
			openOrder(plate);
			String second = openOrder(secondPlate);

			list("customerId", customerId.toString(), "page", "1", "size", "1").andExpect(status().isOk())
				.andExpect(jsonPath("$.items[*].id").value(contains(second)))
				.andExpect(jsonPath("$.totalItems").value(2))
				.andExpect(jsonPath("$.totalPages").value(2));
		}

		@Test
		void shouldListEveryOrderWhenNoFilterIsInformed() throws Exception {
			openOrder(plate);
			openOrder(secondPlate);

			// O banco é compartilhado pelos testes: há pelo menos as duas OS abertas aqui.
			list().andExpect(status().isOk())
				.andExpect(jsonPath("$.page").value(0))
				.andExpect(jsonPath("$.size").value(20))
				.andExpect(jsonPath("$.totalItems").value(greaterThanOrEqualTo(2)))
				.andExpect(jsonPath("$.items", not(empty())));
			list("status", "", "customerId", "", "vehicleId", "").andExpect(status().isOk())
				.andExpect(jsonPath("$.totalItems").value(greaterThanOrEqualTo(2)));
			list("status", "  ", "customerId", "  ", "vehicleId", "  ").andExpect(status().isOk())
				.andExpect(jsonPath("$.totalItems").value(greaterThanOrEqualTo(2)));
		}

		@Test
		void shouldDisregardABlankStatusAmongTheInformedOnes() throws Exception {
			String received = openOrder(plate);

			list("status", "", "customerId", customerId.toString()).andExpect(status().isOk())
				.andExpect(jsonPath("$.items[*].id").value(contains(received)));
			list("status", "", "status", "RECEIVED", "customerId", customerId.toString()).andExpect(status().isOk())
				.andExpect(jsonPath("$.items[*].id").value(contains(received)));
			list("status", "  ", "customerId", customerId.toString()).andExpect(status().isOk())
				.andExpect(jsonPath("$.items[*].id").value(contains(received)));
			list("status", "RECEIVED,", "customerId", customerId.toString()).andExpect(status().isOk())
				.andExpect(jsonPath("$.items[*].id").value(contains(received)));
			list("status", "DELIVERED", "status", "", "customerId", customerId.toString()).andExpect(status().isOk())
				.andExpect(jsonPath("$.totalItems").value(0));
		}

		@Test
		void shouldAnswerNotFoundForAnUnknownCustomerOrVehicleInTheFilter() throws Exception {
			list("customerId", UUID.randomUUID().toString()).andExpect(status().isNotFound())
				.andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
				.andExpect(jsonPath("$.detail").value("Cliente não encontrado."));
			list("vehicleId", UUID.randomUUID().toString()).andExpect(status().isNotFound())
				.andExpect(jsonPath("$.detail").value("Veículo não encontrado."));
		}

		@Test
		void shouldRefuseAnUnknownStatusOrAnInvalidPage() throws Exception {
			list("status", "CANCELLED").andExpect(status().isBadRequest())
				.andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON));
			list("size", "0").andExpect(status().isBadRequest())
				.andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON));
			list("size", "101").andExpect(status().isBadRequest());
			list("page", "-1").andExpect(status().isBadRequest());
		}

		@Test
		void shouldShowTheWholeOrderInTheDetail() throws Exception {
			String orderId = openOrder(plate);
			mockMvc
				.perform(post(PATH + "/" + orderId + "/requested-repair-jobs").with(mechanicToken())
					.contentType(MediaType.APPLICATION_JSON)
					.content("{\"repairJobId\": \"%s\"}".formatted(oilChangeId)))
				.andExpect(status().isOk());

			mockMvc.perform(get(PATH + "/" + orderId).with(token()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.id").value(orderId))
				.andExpect(jsonPath("$.status").value("IN_DIAGNOSIS"))
				.andExpect(jsonPath("$.requestedRepairJobs[0].repairJobId").value(oilChangeId.toString()))
				.andExpect(jsonPath("$.inventoryItems", hasSize(0)))
				.andExpect(jsonPath("$.quote").doesNotExist())
				.andExpect(jsonPath("$.statusHistory[*].toStatus").value(contains("RECEIVED", "IN_DIAGNOSIS")));
		}

		@Test
		void shouldAnswerNotFoundForAnUnknownOrderInTheDetail() throws Exception {
			mockMvc.perform(get(PATH + "/" + UUID.randomUUID()).with(token()))
				.andExpect(status().isNotFound())
				.andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
				.andExpect(jsonPath("$.detail").value("Ordem de serviço não encontrada."));
		}

		@Test
		void shouldRequireAToken() throws Exception {
			mockMvc.perform(get(PATH)).andExpect(status().isUnauthorized());
			mockMvc.perform(get(PATH + "/" + UUID.randomUUID())).andExpect(status().isUnauthorized());
		}

		private String openOrder(String licensePlate) throws Exception {
			String body = open(opening("CPF", cpf, licensePlate, null)).andExpect(status().isCreated())
				.andReturn()
				.getResponse()
				.getContentAsString();
			return JsonPath.read(body, "$.id");
		}

		/** GET na listagem com os parâmetros em pares nome, valor. */
		private ResultActions list(String... params) throws Exception {
			MockHttpServletRequestBuilder request = get(PATH).with(token());
			for (int i = 0; i < params.length; i += 2) {
				request.param(params[i], params[i + 1]);
			}
			return mockMvc.perform(request);
		}

		private RequestPostProcessor mechanicToken() {
			return jwt().jwt(token -> token.subject(mechanicId.toString()).claim("role", EmployeeRole.MECHANIC.name()));
		}

	}

	/**
	 * Tempo médio de execução (issue #47). As execuções terminam em 2101, porque o banco tem
	 * as OS de todos os testes: nenhum outro grava OS nesse ano.
	 */
	@Nested
	class AverageExecutionTime {

		private static final String AVERAGE_PATH = PATH + "/average-execution-time";

		@Test
		void shouldAverageTheExecutionsFinishedInThePeriodInHours() throws Exception {
			saveExecuted("2101-05-01T03:00:00Z", Duration.ofHours(1));
			saveExecuted("2101-06-01T02:59:59Z", Duration.ofHours(2));
			// Já é 1º de junho no fuso da oficina: fica fora de maio
			saveExecuted("2101-06-01T03:00:00Z", Duration.ofHours(10));

			average("2101-05-01", "2101-05-31").andExpect(status().isOk())
				.andExpect(jsonPath("$.averageExecutionTimeInHours").value(1.5))
				.andExpect(jsonPath("$.serviceOrderCount").value(2));
		}

		@Test
		void shouldShowNoAverageWhenNoExecutionFinishedInThePeriod() throws Exception {
			average("2101-01-01", "2101-01-31").andExpect(status().isOk())
				.andExpect(content().json("{\"averageExecutionTimeInHours\": null, \"serviceOrderCount\": 0}"));
		}

		@Test
		void shouldRequireAToken() throws Exception {
			mockMvc.perform(get(AVERAGE_PATH)).andExpect(status().isUnauthorized());
		}

		private ResultActions average(String startDate, String endDate) throws Exception {
			return mockMvc
				.perform(get(AVERAGE_PATH).param("startDate", startDate).param("endDate", endDate).with(token()));
		}

		/** Grava uma OS finalizada, de um veículo novo, com a execução terminada no momento informado. */
		private void saveExecuted(String executionFinishedAt, Duration executionTime) {
			Instant finishedAt = Instant.parse(executionFinishedAt);
			ServiceOrderTestBuilder executed = ServiceOrderTestBuilder.inStatus(ServiceOrderStatus.FINISHED)
				.customerId(customerId)
				.vehicleId(ServiceOrderTestFixtures.insertVehicle(jdbcClient, customerId))
				.mechanicId(ServiceOrderTestFixtures.insertMechanic(jdbcClient))
				.openedBy(attendantId)
				.executionStartedAt(finishedAt.minus(executionTime))
				.executionFinishedAt(finishedAt)
				.finishedAt(finishedAt);
			executed.repairJobs().forEach(job -> ServiceOrderTestFixtures.insertRepairJob(jdbcClient, job.getRepairJobId()));
			executed.inventoryItems()
				.forEach(item -> ServiceOrderTestFixtures.insertInventoryItem(jdbcClient, item.getInventoryItemId()));
			serviceOrderRepository.save(executed.build());
		}

	}

	@Nested
	class AddRepairJob {

		private UUID mechanicId;
		private UUID oilChangeId;
		private UUID alignmentId;

		@BeforeEach
		void mechanicAndCatalog() {
			mechanicId = ServiceOrderTestFixtures.insertMechanic(jdbcClient);
			oilChangeId = UUID.randomUUID();
			ServiceOrderTestFixtures.insertRepairJob(jdbcClient, oilChangeId);
			alignmentId = UUID.randomUUID();
			ServiceOrderTestFixtures.insertRepairJob(jdbcClient, alignmentId);
		}

		@Test
		void shouldStartTheDiagnosisWithTheFirstRepairJobAndKeepRequestedAndUnrequestedApart() throws Exception {
			String orderId = openOrder();

			add(orderId, "requested-repair-jobs", "{\"repairJobId\": \"%s\"}".formatted(oilChangeId))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.id").value(orderId))
				.andExpect(jsonPath("$.status").value("IN_DIAGNOSIS"))
				.andExpect(jsonPath("$.mechanicId").value(mechanicId.toString()))
				.andExpect(jsonPath("$.diagnosisStartedAt", notNullValue()))
				.andExpect(jsonPath("$.requestedRepairJobs[0].repairJobId").value(oilChangeId.toString()))
				.andExpect(jsonPath("$.requestedRepairJobs[0].name").value("Serviço " + oilChangeId))
				.andExpect(jsonPath("$.requestedRepairJobs[0].quantity").value(1))
				.andExpect(jsonPath("$.requestedRepairJobs[0].unitPrice.amount").value(10))
				.andExpect(jsonPath("$.unrequestedRepairJobs", hasSize(0)));

			// A segunda inclusão lê a OS gravada: o serviço solicitado continua lá, separado do novo.
			add(orderId, "unrequested-repair-jobs", "{\"repairJobId\": \"%s\", \"quantity\": 2}".formatted(alignmentId))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.status").value("IN_DIAGNOSIS"))
				.andExpect(jsonPath("$.requestedRepairJobs[*].repairJobId").value(contains(oilChangeId.toString())))
				.andExpect(jsonPath("$.unrequestedRepairJobs[0].repairJobId").value(alignmentId.toString()))
				.andExpect(jsonPath("$.unrequestedRepairJobs[0].quantity").value(2))
				.andExpect(jsonPath("$.unrequestedRepairJobs[0].totalPrice.amount").value(20));
		}

		@Test
		void shouldNotAddTheSameRepairJobTwice() throws Exception {
			String orderId = openOrder();
			add(orderId, "requested-repair-jobs", "{\"repairJobId\": \"%s\"}".formatted(oilChangeId))
				.andExpect(status().isOk());

			expectBusinessRuleViolation(
					add(orderId, "unrequested-repair-jobs", "{\"repairJobId\": \"%s\"}".formatted(oilChangeId)),
					"O serviço já está na OS.");
		}

		@Test
		void shouldNotAddAnInactiveRepairJob() throws Exception {
			UUID inactiveId = UUID.randomUUID();
			ServiceOrderTestFixtures.insertInactiveRepairJob(jdbcClient, inactiveId);

			expectBusinessRuleViolation(
					add(openOrder(), "requested-repair-jobs", "{\"repairJobId\": \"%s\"}".formatted(inactiveId)),
					"O serviço está inativo e não pode ser adicionado a novas OS.");
		}

		@Test
		void shouldNotAddRepairJobAfterTheDiagnosisIsFinished() throws Exception {
			ServiceOrderTestBuilder awaiting = ServiceOrderTestBuilder.inStatus(ServiceOrderStatus.AWAITING_APPROVAL)
				.customerId(customerId)
				.vehicleId(vehicleId)
				.mechanicId(mechanicId)
				.openedBy(attendantId);
			awaiting.repairJobs().forEach(job -> ServiceOrderTestFixtures.insertRepairJob(jdbcClient, job.getRepairJobId()));
			awaiting.inventoryItems()
				.forEach(item -> ServiceOrderTestFixtures.insertInventoryItem(jdbcClient, item.getInventoryItemId()));
			ServiceOrder order = serviceOrderRepository.save(awaiting.build());

			expectInvalidTransition(
					add(order.getId().toString(), "requested-repair-jobs",
							"{\"repairJobId\": \"%s\"}".formatted(oilChangeId)),
					"AWAITING_APPROVAL", "ADD_REQUESTED_REPAIR_JOB",
					"Não é possível adicionar um serviço solicitado pelo cliente: a OS está com status \"Aguardando "
							+ "aprovação\". Serviços e peças só podem ser adicionados até o fim do diagnóstico, que "
							+ "gera o orçamento.");
		}

		@Test
		void shouldAnswerNotFoundForAnUnknownOrderOrRepairJob() throws Exception {
			add(UUID.randomUUID().toString(), "requested-repair-jobs", "{\"repairJobId\": \"%s\"}".formatted(oilChangeId))
				.andExpect(status().isNotFound())
				.andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
				.andExpect(jsonPath("$.detail").value("Ordem de serviço não encontrada."));
			add(openOrder(), "unrequested-repair-jobs", "{\"repairJobId\": \"%s\"}".formatted(UUID.randomUUID()))
				.andExpect(status().isNotFound())
				.andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
				.andExpect(jsonPath("$.detail").value("Serviço não encontrado."));
		}

		@Test
		void shouldListTheInvalidFieldsOfTheBody() throws Exception {
			add(openOrder(), "requested-repair-jobs", "{\"quantity\": 0}").andExpect(status().isBadRequest())
				.andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
				.andExpect(jsonPath("$.errors[*].field").value(containsInAnyOrder("repairJobId", "quantity")));
		}

		@Test
		void shouldRequireAToken() throws Exception {
			mockMvc
				.perform(post(PATH + "/" + UUID.randomUUID() + "/requested-repair-jobs")
					.contentType(MediaType.APPLICATION_JSON)
					.content("{\"repairJobId\": \"%s\"}".formatted(oilChangeId)))
				.andExpect(status().isUnauthorized())
				.andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON));
		}

		private String openOrder() throws Exception {
			String body = open(opening("CPF", cpf, plate, null)).andExpect(status().isCreated())
				.andReturn()
				.getResponse()
				.getContentAsString();
			return JsonPath.read(body, "$.id");
		}

		private ResultActions add(String orderId, String endpoint, String body) throws Exception {
			return mockMvc.perform(post(PATH + "/" + orderId + "/" + endpoint)
				.with(jwt().jwt(token -> token.subject(mechanicId.toString())
					.claim("role", EmployeeRole.MECHANIC.name())))
				.contentType(MediaType.APPLICATION_JSON)
				.content(body));
		}

	}

	@Nested
	class AddInventoryItem {

		private UUID mechanicId;
		private UUID oilId;
		private UUID filterId;

		/** Óleo vendido por litro, com 10 em mãos; filtro vendido por unidade, com 3 em mãos. */
		@BeforeEach
		void mechanicAndStock() throws Exception {
			mechanicId = ServiceOrderTestFixtures.insertMechanic(jdbcClient);
			oilId = UUID.randomUUID();
			ServiceOrderTestFixtures.insertInventoryItem(jdbcClient, oilId, UnitOfMeasure.LITER);
			addStock(oilId, "10");
			filterId = UUID.randomUUID();
			ServiceOrderTestFixtures.insertInventoryItem(jdbcClient, filterId, UnitOfMeasure.UNIT);
			addStock(filterId, "3");
		}

		@Test
		void shouldReserveTheItemStartTheDiagnosisAndKeepTheStockOnHand() throws Exception {
			String orderId = openOrder();

			reserve(orderId, oilId, "4.5").andExpect(status().isOk())
				.andExpect(jsonPath("$.status").value("IN_DIAGNOSIS"))
				.andExpect(jsonPath("$.mechanicId").value(mechanicId.toString()))
				.andExpect(jsonPath("$.diagnosisStartedAt", notNullValue()))
				.andExpect(jsonPath("$.inventoryItems[0].inventoryItemId").value(oilId.toString()))
				.andExpect(jsonPath("$.inventoryItems[0].name").value("Peça " + oilId))
				.andExpect(jsonPath("$.inventoryItems[0].reservedQuantity").value(4.5))
				.andExpect(jsonPath("$.inventoryItems[0].usageStatus").value("RESERVED"))
				.andExpect(jsonPath("$.inventoryItems[0].reservedTotalPrice.amount").value(45));

			expectStock(oilId, 10, 4.5, 5.5);
		}

		@Test
		void shouldAddToTheReservationWhenTheItemIsAlreadyOnTheOrder() throws Exception {
			String orderId = openOrder();
			reserve(orderId, filterId, "1").andExpect(status().isOk());

			reserve(orderId, filterId, "2").andExpect(status().isOk())
				.andExpect(jsonPath("$.inventoryItems", hasSize(1)))
				.andExpect(jsonPath("$.inventoryItems[0].reservedQuantity").value(3));

			expectStock(filterId, 3, 3, 0);
		}

		@Test
		void shouldNotReserveMoreThanIsAvailable() throws Exception {
			String orderId = openOrder();
			reserve(orderId, filterId, "2").andExpect(status().isOk());

			expectBusinessRuleViolation(reserve(orderId, filterId, "2"),
					"Estoque insuficiente de \"Peça " + filterId + "\": quantidade solicitada 2, disponível 1.")
				.andExpect(jsonPath("$.inventoryItemId").value(filterId.toString()))
				.andExpect(jsonPath("$.requestedQuantity").value(2.0))
				.andExpect(jsonPath("$.availableQuantity").value(1.0));
			expectStock(filterId, 3, 2, 1);
			expectOrder(orderId).andExpect(jsonPath("$.inventoryItems", hasSize(1)))
				.andExpect(jsonPath("$.inventoryItems[0].reservedQuantity").value(2));
		}

		@Test
		void shouldKeepTheOrderReceivedOnAStockShortageAndReserveAfterAStockEntry() throws Exception {
			String orderId = openOrder();

			reserve(orderId, filterId, "4").andExpect(status().isUnprocessableContent());

			expectOrder(orderId).andExpect(jsonPath("$.status").value("RECEIVED"))
				.andExpect(jsonPath("$.inventoryItems", hasSize(0)))
				.andExpect(jsonPath("$.statusHistory", hasSize(1)));
			expectStock(filterId, 3, 0, 3);

			addStock(filterId, "1");
			reserve(orderId, filterId, "4").andExpect(status().isOk())
				.andExpect(jsonPath("$.status").value("IN_DIAGNOSIS"));
			expectStock(filterId, 4, 4, 0);
		}

		@Test
		void shouldNotReserveAFractionOfAnItemControlledByUnit() throws Exception {
			expectBusinessRuleViolation(reserve(openOrder(), filterId, "1.5"),
					"Itens controlados por unidade só aceitam quantidades inteiras.");
			expectStock(filterId, 3, 0, 3);
		}

		@Test
		void shouldAnswerNotFoundForAnUnknownOrderOrItem() throws Exception {
			reserve(UUID.randomUUID().toString(), oilId, "1").andExpect(status().isNotFound())
				.andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
				.andExpect(jsonPath("$.detail").value("Ordem de serviço não encontrada."));
			reserve(openOrder(), UUID.randomUUID(), "1").andExpect(status().isNotFound())
				.andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
				.andExpect(jsonPath("$.detail").value("Peça/insumo não encontrada."));
		}

		@Test
		void shouldListTheInvalidFieldsOfTheBody() throws Exception {
			mockMvc
				.perform(post(PATH + "/" + openOrder() + "/inventory-items").with(mechanicToken())
					.contentType(MediaType.APPLICATION_JSON)
					.content("{\"quantity\": 0}"))
				.andExpect(status().isBadRequest())
				.andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
				.andExpect(jsonPath("$.errors[*].field").value(containsInAnyOrder("inventoryItemId", "quantity")));
		}

		private String openOrder() throws Exception {
			String body = open(opening("CPF", cpf, plate, null)).andExpect(status().isCreated())
				.andReturn()
				.getResponse()
				.getContentAsString();
			return JsonPath.read(body, "$.id");
		}

		private ResultActions reserve(String orderId, UUID inventoryItemId, String quantity) throws Exception {
			return mockMvc.perform(post(PATH + "/" + orderId + "/inventory-items").with(mechanicToken())
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"inventoryItemId\": \"%s\", \"quantity\": %s}".formatted(inventoryItemId, quantity)));
		}

		private void addStock(UUID inventoryItemId, String quantity) throws Exception {
			mockMvc
				.perform(post("/inventory-items/" + inventoryItemId + "/stock-entries").with(mechanicToken())
					.contentType(MediaType.APPLICATION_JSON)
					.content("{\"quantity\": %s}".formatted(quantity)))
				.andExpect(status().isOk());
		}

		private ResultActions expectOrder(String orderId) throws Exception {
			return mockMvc.perform(get(PATH + "/" + orderId).with(mechanicToken())).andExpect(status().isOk());
		}

		/** As quantidades do item lidas pela API do estoque. */
		private void expectStock(UUID inventoryItemId, double onHand, double reserved, double available)
				throws Exception {
			mockMvc.perform(get("/inventory-items/" + inventoryItemId).with(mechanicToken()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.onHandQuantity").value(onHand))
				.andExpect(jsonPath("$.reservedQuantity").value(reserved))
				.andExpect(jsonPath("$.availableQuantity").value(available));
		}

		private RequestPostProcessor mechanicToken() {
			return jwt().jwt(token -> token.subject(mechanicId.toString()).claim("role", EmployeeRole.MECHANIC.name()));
		}

	}

	@Nested
	class FinishDiagnosis {

		private UUID mechanicId;
		private UUID oilChangeId;
		private UUID oilId;

		/** Troca de óleo a R$ 10 no catálogo; óleo a R$ 10 o litro, com 10 litros em mãos. */
		@BeforeEach
		void mechanicCatalogAndStock() throws Exception {
			mechanicId = ServiceOrderTestFixtures.insertMechanic(jdbcClient);
			oilChangeId = UUID.randomUUID();
			ServiceOrderTestFixtures.insertRepairJob(jdbcClient, oilChangeId);
			oilId = UUID.randomUUID();
			ServiceOrderTestFixtures.insertInventoryItem(jdbcClient, oilId, UnitOfMeasure.LITER);
			mockMvc
				.perform(post("/inventory-items/" + oilId + "/stock-entries").with(mechanicToken())
					.contentType(MediaType.APPLICATION_JSON)
					.content("{\"quantity\": 10}"))
				.andExpect(status().isOk());
		}

		@Test
		void shouldAwaitApprovalWithAPendingQuoteAtThePricesOfWhenTheItemsWereAdded() throws Exception {
			String orderId = openOrder();
			addItem(orderId, "requested-repair-jobs", "{\"repairJobId\": \"%s\", \"quantity\": 2}".formatted(oilChangeId));
			addItem(orderId, "inventory-items", "{\"inventoryItemId\": \"%s\", \"quantity\": 2.5}".formatted(oilId));
			// O preço de tabela muda depois da inclusão: o orçamento usa o preço congelado na OS (ADR-0025)
			mockMvc
				.perform(put("/repair-jobs/" + oilChangeId).with(mechanicToken())
					.contentType(MediaType.APPLICATION_JSON)
					.content("{\"name\": \"Troca de óleo %s\", \"price\": 99}".formatted(oilChangeId)))
				.andExpect(status().isOk());

			finish(orderId).andExpect(status().isOk())
				.andExpect(jsonPath("$.quoteEmailSent").value(true))
				.andExpect(jsonPath("$.serviceOrder.id").value(orderId))
				.andExpect(jsonPath("$.serviceOrder.status").value("AWAITING_APPROVAL"))
				.andExpect(jsonPath("$.serviceOrder.mechanicId").value(mechanicId.toString()))
				.andExpect(jsonPath("$.serviceOrder.diagnosisFinishedAt", notNullValue()))
				.andExpect(jsonPath("$.serviceOrder.quote.servicesTotal.amount").value(20))
				.andExpect(jsonPath("$.serviceOrder.quote.partsTotal.amount").value(25))
				.andExpect(jsonPath("$.serviceOrder.quote.totalAmount.amount").value(45))
				.andExpect(jsonPath("$.serviceOrder.quote.totalAmount.currency").value("BRL"))
				.andExpect(jsonPath("$.serviceOrder.quote.status").value("PENDING"))
				.andExpect(jsonPath("$.serviceOrder.quote.generatedAt", notNullValue()))
				.andExpect(jsonPath("$.serviceOrder.quote.decidedAt").doesNotExist());

			// A mudança de status e o orçamento foram gravados juntos
			ServiceOrder saved = serviceOrderRepository.findById(UUID.fromString(orderId)).orElseThrow();
			assertThat(saved.getStatus()).isEqualTo(ServiceOrderStatus.AWAITING_APPROVAL);
			assertThat(saved.getQuote()).hasValueSatisfying(quote -> {
				assertThat(quote.getTotalAmount().amount()).isEqualByComparingTo("45");
				assertThat(quote.getGeneratedAt()).isEqualTo(saved.getDiagnosisFinishedAt());
			});
		}

		@Test
		void shouldEmailTheQuoteToTheCustomerWithDecisionLinksWhoseTokenIsStoredOnlyAsHash() throws Exception {
			String orderId = openOrder();
			addItem(orderId, "requested-repair-jobs", "{\"repairJobId\": \"%s\"}".formatted(oilChangeId));

			finish(orderId).andExpect(status().isOk()).andExpect(jsonPath("$.quoteEmailSent").value(true));

			ArgumentCaptor<SimpleMailMessage> email = ArgumentCaptor.forClass(SimpleMailMessage.class);
			verify(mailSender).send(email.capture());
			assertThat(email.getValue().getTo()).containsExactly("cliente@teste.com");
			assertThat(email.getValue().getSubject()).contains(plate);
			Matcher link = Pattern.compile("http://localhost:8080/quote-decisions/([A-Za-z0-9_-]{43})\\?decision=APPROVED")
				.matcher(email.getValue().getText());
			assertThat(link.find()).isTrue();
			String token = link.group(1);
			assertThat(ServiceOrderTestFixtures.quoteDecisionTokenHash(jdbcClient, UUID.fromString(orderId)))
				.isEqualTo(decisionTokens.hash(token))
				.isNotEqualTo(token);
		}

		@Test
		void shouldKeepTheDiagnosisFinishedWhenTheEmailCannotBeSent() throws Exception {
			String orderId = openOrder();
			addItem(orderId, "requested-repair-jobs", "{\"repairJobId\": \"%s\"}".formatted(oilChangeId));
			doThrow(new MailSendException("SMTP fora do ar")).when(mailSender).send(any(SimpleMailMessage.class));

			finish(orderId).andExpect(status().isOk())
				.andExpect(jsonPath("$.quoteEmailSent").value(false))
				.andExpect(jsonPath("$.serviceOrder.status").value("AWAITING_APPROVAL"));

			assertThat(serviceOrderRepository.findById(UUID.fromString(orderId)).orElseThrow().getStatus())
				.isEqualTo(ServiceOrderStatus.AWAITING_APPROVAL);
		}

		@Test
		void shouldNotFinishTheDiagnosisTwiceNorAcceptItemsAfterIt() throws Exception {
			String orderId = openOrder();
			addItem(orderId, "requested-repair-jobs", "{\"repairJobId\": \"%s\"}".formatted(oilChangeId));
			finish(orderId).andExpect(status().isOk());

			expectInvalidTransition(finish(orderId), "AWAITING_APPROVAL", "FINISH_DIAGNOSIS",
					"Não é possível finalizar o diagnóstico: a OS está com status \"Aguardando aprovação\". "
							+ "O diagnóstico já foi finalizado.");
			expectInvalidTransition(
					mockMvc.perform(post(PATH + "/" + orderId + "/inventory-items").with(mechanicToken())
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"inventoryItemId\": \"%s\", \"quantity\": 1}".formatted(oilId))),
					"AWAITING_APPROVAL", "ADD_INVENTORY_ITEM",
					"Não é possível adicionar uma peça/insumo: a OS está com status \"Aguardando aprovação\". "
							+ "Serviços e peças só podem ser adicionados até o fim do diagnóstico, que gera o "
							+ "orçamento.");
		}

		@Test
		void shouldNotFinishTheDiagnosisOfAReceivedOrder() throws Exception {
			expectInvalidTransition(finish(openOrder()), "RECEIVED", "FINISH_DIAGNOSIS",
					"Não é possível finalizar o diagnóstico: a OS está com status \"Recebida\". "
							+ "O diagnóstico ainda não foi iniciado: adicione um serviço ou uma peça antes.");
		}

		@Test
		void shouldAnswerNotFoundForAnUnknownOrder() throws Exception {
			finish(UUID.randomUUID().toString()).andExpect(status().isNotFound())
				.andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
				.andExpect(jsonPath("$.detail").value("Ordem de serviço não encontrada."));
		}

		@Test
		void shouldRequireAToken() throws Exception {
			mockMvc.perform(post(PATH + "/" + UUID.randomUUID() + "/diagnosis/finish"))
				.andExpect(status().isUnauthorized())
				.andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON));
		}

		private String openOrder() throws Exception {
			String body = open(opening("CPF", cpf, plate, null)).andExpect(status().isCreated())
				.andReturn()
				.getResponse()
				.getContentAsString();
			return JsonPath.read(body, "$.id");
		}

		private void addItem(String orderId, String endpoint, String body) throws Exception {
			mockMvc
				.perform(post(PATH + "/" + orderId + "/" + endpoint).with(mechanicToken())
					.contentType(MediaType.APPLICATION_JSON)
					.content(body))
				.andExpect(status().isOk());
		}

		private ResultActions finish(String orderId) throws Exception {
			return mockMvc.perform(post(PATH + "/" + orderId + "/diagnosis/finish").with(mechanicToken()));
		}

		private RequestPostProcessor mechanicToken() {
			return jwt().jwt(token -> token.subject(mechanicId.toString()).claim("role", EmployeeRole.MECHANIC.name()));
		}

	}

	/**
	 * Do orçamento à entrega (fluxos 1.7 a 1.9; ADR-0006, ADR-0028): o cliente decide pelo
	 * link do e-mail, e os funcionários iniciam e finalizam a execução e registram a entrega.
	 */
	@Nested
	class Execution {

		private static final Pattern APPROVE_LINK = Pattern
			.compile("http://localhost:8080/quote-decisions/([A-Za-z0-9_-]{43})\\?decision=APPROVED");

		private UUID mechanicId;
		private UUID oilId;
		private String orderId;
		private String decisionToken;

		/**
		 * OS aguardando aprovação: troca de óleo e 2,5 litros de óleo reservados de 10 em
		 * mãos. O token de decisão vem do e-mail do orçamento entregue ao provedor simulado.
		 */
		@BeforeEach
		void orderAwaitingApproval() throws Exception {
			mechanicId = ServiceOrderTestFixtures.insertMechanic(jdbcClient);
			UUID oilChangeId = UUID.randomUUID();
			ServiceOrderTestFixtures.insertRepairJob(jdbcClient, oilChangeId);
			oilId = UUID.randomUUID();
			ServiceOrderTestFixtures.insertInventoryItem(jdbcClient, oilId, UnitOfMeasure.LITER);
			perform(post("/inventory-items/" + oilId + "/stock-entries"), "{\"quantity\": 10}");
			String opened = open(opening("CPF", cpf, plate, null)).andExpect(status().isCreated())
				.andReturn()
				.getResponse()
				.getContentAsString();
			orderId = JsonPath.read(opened, "$.id");
			perform(post(PATH + "/" + orderId + "/requested-repair-jobs"),
					"{\"repairJobId\": \"%s\"}".formatted(oilChangeId));
			perform(post(PATH + "/" + orderId + "/inventory-items"),
					"{\"inventoryItemId\": \"%s\", \"quantity\": 2.5}".formatted(oilId));
			mockMvc.perform(post(PATH + "/" + orderId + "/diagnosis/finish").with(mechanicToken()))
				.andExpect(status().isOk());
			ArgumentCaptor<SimpleMailMessage> quoteEmail = ArgumentCaptor.forClass(SimpleMailMessage.class);
			verify(mailSender).send(quoteEmail.capture());
			Matcher link = APPROVE_LINK.matcher(quoteEmail.getValue().getText());
			assertThat(link.find()).isTrue();
			decisionToken = link.group(1);
		}

		@Test
		void shouldTakeAnApprovedOrderThroughExecutionUntilTheDelivery() throws Exception {
			decide("APPROVED");

			action("execution/start").andExpect(status().isOk())
				.andExpect(jsonPath("$.status").value("IN_PROGRESS"))
				.andExpect(jsonPath("$.executionStartedAt", notNullValue()))
				.andExpect(jsonPath("$.executionFinishedAt").doesNotExist())
				.andExpect(jsonPath("$.inventoryItems[0].usageStatus").value("RESERVED"));

			action("execution/finish").andExpect(status().isOk())
				.andExpect(jsonPath("$.finishedOrderEmailSent").value(true))
				.andExpect(jsonPath("$.serviceOrder.status").value("FINISHED"))
				.andExpect(jsonPath("$.serviceOrder.executionFinishedAt", notNullValue()))
				.andExpect(jsonPath("$.serviceOrder.finishedAt", notNullValue()))
				.andExpect(jsonPath("$.serviceOrder.deliveredAt").doesNotExist())
				// A reserva que não foi usada no serviço é liberada (ADR-0028)
				.andExpect(jsonPath("$.serviceOrder.inventoryItems[0].usageStatus").value("RELEASED"));
			expectStock(10, 0);
			ServiceOrder finished = serviceOrderRepository.findById(UUID.fromString(orderId)).orElseThrow();
			assertThat(finished.getStatus()).isEqualTo(ServiceOrderStatus.FINISHED);
			assertThat(finished.getExecutionFinishedAt()).isEqualTo(finished.getFinishedAt());

			// O 1º e-mail é o orçamento; o 2º, o aviso de OS finalizada (fluxo 1.9)
			ArgumentCaptor<SimpleMailMessage> emails = ArgumentCaptor.forClass(SimpleMailMessage.class);
			verify(mailSender, times(2)).send(emails.capture());
			SimpleMailMessage finishedEmail = emails.getAllValues().getLast();
			assertThat(finishedEmail.getSubject()).isEqualTo("Seu veículo " + plate + " está pronto para retirada");
			assertThat(finishedEmail.getText()).contains("O serviço foi concluído.").doesNotContain("não foi executado");

			action("delivery").andExpect(status().isOk())
				.andExpect(jsonPath("$.status").value("DELIVERED"))
				.andExpect(jsonPath("$.deliveredAt", notNullValue()))
				// Uma transição por status, na ordem do fluxo, com quem a executou (issue #35)
				.andExpect(jsonPath("$.statusHistory[*].toStatus").value(contains("RECEIVED", "IN_DIAGNOSIS",
						"AWAITING_APPROVAL", "IN_PROGRESS", "FINISHED", "DELIVERED")))
				.andExpect(jsonPath("$.statusHistory[*].fromStatus").value(
						contains(null, "RECEIVED", "IN_DIAGNOSIS", "AWAITING_APPROVAL", "IN_PROGRESS", "FINISHED")))
				.andExpect(jsonPath("$.statusHistory[*].changedBy").value(contains(attendantId.toString(),
						mechanicId.toString(), mechanicId.toString(), mechanicId.toString(), mechanicId.toString(),
						mechanicId.toString())));
			ServiceOrder delivered = serviceOrderRepository.findById(UUID.fromString(orderId)).orElseThrow();
			assertThat(delivered.getStatusHistory()).extracting(ServiceOrderStatusChange::getChangedAt)
				.containsExactly(delivered.getOpenedAt(), delivered.getDiagnosisStartedAt(),
						delivered.getDiagnosisFinishedAt(), delivered.getExecutionStartedAt(), delivered.getFinishedAt(),
						delivered.getDeliveredAt());
			// Entregue, a OS deixa de estar em aberto: o veículo pode ter uma OS nova
			open(opening("CPF", cpf, plate, null)).andExpect(status().isCreated());
		}

		@Test
		void shouldDeductTheUsedQuantityFromTheStockAndKeepItAfterTheExecution() throws Exception {
			startTheExecution();

			useOil("2.5").andExpect(status().isOk())
				.andExpect(jsonPath("$.status").value("IN_PROGRESS"))
				.andExpect(jsonPath("$.inventoryItems[0].usageStatus").value("USED"))
				.andExpect(jsonPath("$.inventoryItems[0].reservedQuantity").value(2.5))
				.andExpect(jsonPath("$.inventoryItems[0].usedQuantity").value(2.5));
			expectStock(7.5, 0);

			// O fim da execução só libera o que ainda está reservado (ADR-0028)
			action("execution/finish").andExpect(status().isOk())
				.andExpect(jsonPath("$.serviceOrder.inventoryItems[0].usageStatus").value("USED"));
			expectStock(7.5, 0);
		}

		@Test
		void shouldReturnTheLeftoverToTheStockWhenLessThanTheReservedIsUsed() throws Exception {
			startTheExecution();

			useOil("2").andExpect(status().isOk())
				.andExpect(jsonPath("$.inventoryItems[0].usageStatus").value("USED"))
				.andExpect(jsonPath("$.inventoryItems[0].reservedQuantity").value(2.5))
				.andExpect(jsonPath("$.inventoryItems[0].usedQuantity").value(2.0));

			expectStock(8, 0);
		}

		@Test
		void shouldReleaseTheReservationOfAnItemThatIsNotUsed() throws Exception {
			startTheExecution();

			releaseOil().andExpect(status().isOk())
				.andExpect(jsonPath("$.status").value("IN_PROGRESS"))
				.andExpect(jsonPath("$.inventoryItems[0].usageStatus").value("RELEASED"))
				.andExpect(jsonPath("$.inventoryItems[0].usedQuantity").doesNotExist());

			expectStock(10, 0);
		}

		@Test
		void shouldResolveEachReservedItemOnlyOnce() throws Exception {
			startTheExecution();
			useOil("2").andExpect(status().isOk());

			expectBusinessRuleViolation(useOil("0.5"), "A peça/insumo já foi utilizada nesta OS.");
			expectBusinessRuleViolation(releaseOil(), "A peça/insumo já foi utilizada nesta OS.");

			expectStock(8, 0);
		}

		@Test
		void shouldNotUseMoreThanTheReservedQuantity() throws Exception {
			startTheExecution();

			expectBusinessRuleViolation(useOil("2.501"),
					"A quantidade usada não pode ser maior que a quantidade reservada para a OS.");

			expectStock(10, 2.5);
		}

		@Test
		void shouldNotResolveAnItemOutsideTheExecution() throws Exception {
			decide("APPROVED");

			expectInvalidTransition(useOil("1"), "AWAITING_APPROVAL", "USE_INVENTORY_ITEM",
					"Não é possível utilizar uma peça/insumo: a OS está com status \"Aguardando aprovação\". "
							+ "A execução ainda não foi iniciada.");
			expectInvalidTransition(releaseOil(), "AWAITING_APPROVAL", "RELEASE_INVENTORY_ITEM_RESERVATION",
					"Não é possível liberar a reserva de uma peça/insumo: a OS está com status "
							+ "\"Aguardando aprovação\". A execução ainda não foi iniciada.");

			expectStock(10, 2.5);
		}

		@Test
		void shouldAnswerNotFoundForAnItemThatIsNotOnTheOrder() throws Exception {
			startTheExecution();
			String unknownItem = PATH + "/" + orderId + "/inventory-items/" + UUID.randomUUID();

			for (MockHttpServletRequestBuilder request : List.of(
					post(unknownItem + "/usage").contentType(MediaType.APPLICATION_JSON).content("{\"usedQuantity\": 1}"),
					post(unknownItem + "/release"))) {
				mockMvc.perform(request.with(mechanicToken()))
					.andExpect(status().isNotFound())
					.andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
					.andExpect(jsonPath("$.detail").value("A peça/insumo não está nesta OS."));
			}
		}

		@Test
		void shouldRejectAnInvalidUsedQuantity() throws Exception {
			startTheExecution();

			for (String quantity : new String[] { "null", "0", "-1", "1.2345" }) {
				useOil(quantity).andExpect(status().isBadRequest())
					.andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
					.andExpect(jsonPath("$.errors[*].field").value(contains("usedQuantity")));
			}
		}

		@Test
		void shouldDeliverTheVehicleOfAnOrderWhoseQuoteWasRejected() throws Exception {
			decide("REJECTED");

			expectInvalidTransition(action("execution/start"), "FINISHED", "START_EXECUTION",
					"Não é possível iniciar a execução: a OS está com status \"Finalizada\". A OS já foi finalizada.");
			action("delivery").andExpect(status().isOk())
				.andExpect(jsonPath("$.status").value("DELIVERED"))
				.andExpect(jsonPath("$.executionStartedAt").doesNotExist())
				// Sem execução: a OS vai de Aguardando aprovação direto para Finalizada, pelo cliente
				.andExpect(jsonPath("$.statusHistory[*].toStatus")
					.value(contains("RECEIVED", "IN_DIAGNOSIS", "AWAITING_APPROVAL", "FINISHED", "DELIVERED")))
				.andExpect(jsonPath("$.statusHistory[3].fromStatus").value("AWAITING_APPROVAL"))
				.andExpect(jsonPath("$.statusHistory[3].changedBy").doesNotExist())
				.andExpect(jsonPath("$.statusHistory[4].changedBy").value(mechanicId.toString()));
		}

		/**
		 * O relatório de tempo médio lê os marcos gravados pelo próprio fluxo. Outros testes
		 * também gravam OS executadas no mesmo banco: só a diferença importa.
		 */
		@Test
		void shouldCountTheOrderInTheAverageExecutionTimeOnlyAfterItsExecutionFinishes() throws Exception {
			int before = executedOrders();

			startTheExecution();
			assertThat(executedOrders()).isEqualTo(before);

			action("execution/finish").andExpect(status().isOk());
			assertThat(executedOrders()).isEqualTo(before + 1);

			action("delivery").andExpect(status().isOk());
			assertThat(executedOrders()).isEqualTo(before + 1);
		}

		@Test
		void shouldNotCountARejectedOrderInTheAverageExecutionTime() throws Exception {
			int before = executedOrders();

			decide("REJECTED");
			action("delivery").andExpect(status().isOk());

			assertThat(executedOrders()).isEqualTo(before);
		}

		@Test
		void shouldNotStartTheExecutionBeforeTheCustomerApprovesTheQuote() throws Exception {
			expectInvalidTransition(action("execution/start"), "AWAITING_APPROVAL", "START_EXECUTION",
					"Não é possível iniciar a execução: a OS está com status \"Aguardando aprovação\". "
							+ "O orçamento ainda não foi aprovado pelo cliente.");
			assertThat(serviceOrderRepository.findById(UUID.fromString(orderId)).orElseThrow().getStatus())
				.isEqualTo(ServiceOrderStatus.AWAITING_APPROVAL);
		}

		@Test
		void shouldRefuseTheStepsOutOfOrder() throws Exception {
			decide("APPROVED");
			expectInvalidTransition(action("execution/finish"), "AWAITING_APPROVAL", "FINISH_EXECUTION",
					"Não é possível finalizar a execução: a OS está com status \"Aguardando aprovação\". "
							+ "A execução ainda não foi iniciada.");
			expectInvalidTransition(action("delivery"), "AWAITING_APPROVAL", "DELIVER_VEHICLE",
					"Não é possível entregar o veículo: a OS está com status \"Aguardando aprovação\". "
							+ "O veículo só pode ser entregue depois de a OS ser finalizada.");

			action("execution/start").andExpect(status().isOk());
			expectInvalidTransition(action("execution/start"), "IN_PROGRESS", "START_EXECUTION",
					"Não é possível iniciar a execução: a OS está com status \"Em execução\". "
							+ "A execução já foi iniciada.");

			action("execution/finish").andExpect(status().isOk());
			expectInvalidTransition(action("execution/finish"), "FINISHED", "FINISH_EXECUTION",
					"Não é possível finalizar a execução: a OS está com status \"Finalizada\". "
							+ "A OS já foi finalizada.");

			action("delivery").andExpect(status().isOk());
			expectInvalidTransition(action("delivery"), "DELIVERED", "DELIVER_VEHICLE",
					"Não é possível entregar o veículo: a OS está com status \"Entregue\". "
							+ "O veículo já foi entregue.");
		}

		@Test
		void shouldKeepTheOrderFinishedWhenTheEmailCannotBeSent() throws Exception {
			decide("APPROVED");
			action("execution/start").andExpect(status().isOk());
			doThrow(new MailSendException("SMTP fora do ar")).when(mailSender).send(any(SimpleMailMessage.class));

			action("execution/finish").andExpect(status().isOk())
				.andExpect(jsonPath("$.finishedOrderEmailSent").value(false))
				.andExpect(jsonPath("$.serviceOrder.status").value("FINISHED"));

			assertThat(serviceOrderRepository.findById(UUID.fromString(orderId)).orElseThrow().getStatus())
				.isEqualTo(ServiceOrderStatus.FINISHED);
			expectStock(10, 0);
		}

		@Test
		void shouldAnswerNotFoundForAnUnknownOrder() throws Exception {
			for (String endpoint : new String[] { "execution/start", "execution/finish", "delivery" }) {
				mockMvc.perform(post(PATH + "/" + UUID.randomUUID() + "/" + endpoint).with(mechanicToken()))
					.andExpect(status().isNotFound())
					.andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
					.andExpect(jsonPath("$.detail").value("Ordem de serviço não encontrada."));
			}
		}

		@Test
		void shouldRequireAToken() throws Exception {
			for (String endpoint : new String[] { "execution/start", "execution/finish", "delivery",
					"inventory-items/" + oilId + "/usage", "inventory-items/" + oilId + "/release" }) {
				mockMvc.perform(post(PATH + "/" + orderId + "/" + endpoint))
					.andExpect(status().isUnauthorized())
					.andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON));
			}
		}

		/** O cliente confirma a decisão na página do link do e-mail, sem JWT. */
		private void decide(String decision) throws Exception {
			mockMvc.perform(post("/quote-decisions/" + decisionToken).param("decision", decision))
				.andExpect(status().isSeeOther());
		}

		/** Quantas OS entram no tempo médio de execução, em qualquer data. */
		private int executedOrders() throws Exception {
			String report = mockMvc.perform(get(PATH + "/average-execution-time").with(mechanicToken()))
				.andExpect(status().isOk())
				.andReturn()
				.getResponse()
				.getContentAsString();
			return JsonPath.<Integer>read(report, "$.serviceOrderCount");
		}

		private void startTheExecution() throws Exception {
			decide("APPROVED");
			action("execution/start").andExpect(status().isOk());
		}

		private ResultActions useOil(String quantity) throws Exception {
			return mockMvc.perform(post(PATH + "/" + orderId + "/inventory-items/" + oilId + "/usage")
				.with(mechanicToken())
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"usedQuantity\": %s}".formatted(quantity)));
		}

		private ResultActions releaseOil() throws Exception {
			return action("inventory-items/" + oilId + "/release");
		}

		private ResultActions action(String endpoint) throws Exception {
			return mockMvc.perform(post(PATH + "/" + orderId + "/" + endpoint).with(mechanicToken()));
		}

		private void perform(MockHttpServletRequestBuilder request, String body) throws Exception {
			mockMvc.perform(request.with(mechanicToken()).contentType(MediaType.APPLICATION_JSON).content(body))
				.andExpect(status().isOk());
		}

		private void expectStock(double onHand, double reserved) throws Exception {
			mockMvc.perform(get("/inventory-items/" + oilId).with(mechanicToken()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.onHandQuantity").value(onHand))
				.andExpect(jsonPath("$.reservedQuantity").value(reserved));
		}

		private RequestPostProcessor mechanicToken() {
			return jwt().jwt(token -> token.subject(mechanicId.toString()).claim("role", EmployeeRole.MECHANIC.name()));
		}

	}

	private ResultActions open(String body) throws Exception {
		return mockMvc.perform(post(PATH).with(token()).contentType(MediaType.APPLICATION_JSON).content(body));
	}

	private static ResultActions expectBusinessRuleViolation(ResultActions result, String detail) throws Exception {
		return result.andExpect(status().isUnprocessableContent())
			.andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
			.andExpect(jsonPath("$.title").value("Regra de negócio violada"))
			.andExpect(jsonPath("$.detail").value(detail));
	}

	/** Transição fora da máquina de estados (issue #33): 422 com o status atual e a ação tentada. */
	private static void expectInvalidTransition(ResultActions result, String currentStatus, String attemptedAction,
			String detail) throws Exception {
		expectBusinessRuleViolation(result, detail);
		result.andExpect(jsonPath("$.currentStatus").value(currentStatus))
			.andExpect(jsonPath("$.attemptedAction").value(attemptedAction));
	}

	private static String opening(String documentType, String documentNumber, String licensePlate, String notes) {
		return """
				{"documentType": "%s", "documentNumber": "%s", "licensePlate": "%s", "notes": %s}
				""".formatted(documentType, documentNumber, licensePlate,
				notes == null ? "null" : "\"" + notes + "\"");
	}

	/** Token simulado do atendente do teste, que está cadastrado e abre as OS. */
	private RequestPostProcessor token() {
		return jwt().jwt(token -> token.subject(attendantId.toString()).claim("role", EmployeeRole.ATTENDANT.name()));
	}

}
