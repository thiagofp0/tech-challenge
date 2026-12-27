package com.techchallenge.autorepair.infrastructure.controllers;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.verify;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.jayway.jsonpath.JsonPath;
import com.techchallenge.autorepair.core.domain.entities.ServiceOrder;
import com.techchallenge.autorepair.core.domain.enums.EmployeeRole;
import com.techchallenge.autorepair.core.domain.enums.InventoryItemUsageStatus;
import com.techchallenge.autorepair.core.domain.enums.QuoteStatus;
import com.techchallenge.autorepair.core.domain.enums.ServiceOrderStatus;
import com.techchallenge.autorepair.core.domain.enums.UnitOfMeasure;
import com.techchallenge.autorepair.core.domain.events.InventoryItemReservationReleased;
import com.techchallenge.autorepair.core.domain.events.InventoryItemUsed;
import com.techchallenge.autorepair.core.domain.events.StockDeducted;
import com.techchallenge.autorepair.core.repositories.ServiceOrderRepository;
import com.techchallenge.autorepair.core.services.ServiceOrderService;
import com.techchallenge.autorepair.infrastructure.plugin.config.database.PostgresTestcontainersConfig;
import com.techchallenge.autorepair.infrastructure.plugin.events.PublishedDomainEvent;
import com.techchallenge.autorepair.infrastructure.plugin.repositories.ServiceOrderTestFixtures;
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
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

/**
 * Atomicidade dos fluxos principais (issue #38, ADR-0024) de ponta a ponta, com banco real
 * (Testcontainers): uma falha no meio de um comando não deixa nada gravado pela metade.
 * <p>
 * A falha é injetada no {@link ServiceOrderService} real, embrulhado por um spy e ligado
 * só no teste que precisa: ou a gravação da OS termina e logo depois o comando falha, ou
 * outra operação muda a OS entre a leitura e a gravação (lock otimista). No fim do
 * diagnóstico, que grava um só agregado, a falha vem do próprio banco, no meio da gravação
 * da OS. Em todos os casos o teste confere, depois, que a OS e o estoque continuam como
 * antes do comando e que nenhum e-mail saiu nem evento de domínio foi publicado.
 * <p>
 * O fluxo da OS é sempre o mesmo: troca de óleo e 2,5 litros de óleo (de 10 em mãos).
 * Cada teste cria o próprio cliente, veículo, funcionários e itens, porque o banco é
 * compartilhado entre os testes.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(PostgresTestcontainersConfig.class)
@RecordApplicationEvents
class ServiceOrderTransactionsIntegrationTest {

	private static final String PATH = "/service-orders";

	private static final Pattern APPROVE_LINK = Pattern
		.compile("http://localhost:8080/quote-decisions/([A-Za-z0-9_-]{43})\\?decision=APPROVED");

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private JdbcClient jdbcClient;

	@Autowired
	private ServiceOrderRepository serviceOrderRepository;

	@MockitoSpyBean
	private ServiceOrderService serviceOrderService;

	/** O provedor de e-mail é simulado: os testes conferem que nada foi enviado. */
	@MockitoBean
	private JavaMailSender mailSender;

	/** Os eventos publicados no teste, para conferir que um comando que falhou não publicou nada. */
	@Autowired
	private ApplicationEvents applicationEvents;

	private String cpf;
	private String plate;
	private UUID attendantId;
	private UUID mechanicId;
	private UUID oilChangeId;
	private UUID oilId;
	private String orderId;

	@BeforeEach
	void customerVehicleCatalogAndStock() throws Exception {
		cpf = ServiceOrderTestFixtures.randomCpf();
		plate = ServiceOrderTestFixtures.randomLicensePlate();
		UUID customerId = ServiceOrderTestFixtures.insertCustomer(jdbcClient, cpf);
		ServiceOrderTestFixtures.insertVehicle(jdbcClient, customerId, plate);
		attendantId = ServiceOrderTestFixtures.insertAttendant(jdbcClient);
		mechanicId = ServiceOrderTestFixtures.insertMechanic(jdbcClient);
		oilChangeId = UUID.randomUUID();
		ServiceOrderTestFixtures.insertRepairJob(jdbcClient, oilChangeId);
		oilId = UUID.randomUUID();
		ServiceOrderTestFixtures.insertInventoryItem(jdbcClient, oilId, UnitOfMeasure.LITER);
		asMechanic(post("/inventory-items/" + oilId + "/stock-entries"), "{\"quantity\": 10}")
			.andExpect(status().isOk());
		String opened = mockMvc
			.perform(post(PATH).with(employee(attendantId, EmployeeRole.ATTENDANT))
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"documentType": "CPF", "documentNumber": "%s", "licensePlate": "%s"}
						""".formatted(cpf, plate)))
			.andExpect(status().isCreated())
			.andReturn()
			.getResponse()
			.getContentAsString();
		orderId = JsonPath.read(opened, "$.id");
	}

	/** Inclusão de peça: a reserva no estoque e a linha na OS (issue #28). */
	@Nested
	class AddInventoryItem {

		@Test
		void shouldUndoTheReservationWhenTheCommandFailsAfterSavingTheOrder() throws Exception {
			failRightAfterSavingTheOrder();

			reserveOil().andExpect(status().isInternalServerError())
				.andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON));

			// Nem a reserva, nem a linha, nem o diagnóstico que a primeira peça iniciaria
			expectStock(10, 0);
			expectNoEmailAndNoDomainEvent();
			ServiceOrder order = order();
			assertThat(order.getStatus()).isEqualTo(ServiceOrderStatus.RECEIVED);
			assertThat(order.getInventoryItems()).isEmpty();
			assertThat(order.getMechanicId()).isNull();
			assertThat(order.getStatusHistory()).hasSize(1);
		}

		@Test
		void shouldUndoTheReservationWhenAnotherOperationChangedTheOrder() throws Exception {
			changeTheOrderConcurrentlyBeforeSavingIt();

			reserveOil().andExpect(status().isConflict())
				.andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
				.andExpect(jsonPath("$.title").value("Conflito de atualização"));

			expectStock(10, 0);
			assertThat(order().getInventoryItems()).isEmpty();
			expectNoEmailAndNoDomainEvent();
		}

	}

	/** Fim do diagnóstico: o status e o orçamento numa só gravação da OS (ADR-0006). */
	@Nested
	class FinishDiagnosis {

		@BeforeEach
		void orderInDiagnosis() throws Exception {
			addOilChangeAndReserveOil();
			clearInvocations(mailSender);
			applicationEvents.clear();
		}

		/**
		 * O token é de um funcionário que não existe: a OS e o orçamento já foram gravados
		 * quando o banco recusa a transição do histórico, que aponta para o funcionário. A
		 * gravação inteira da OS é desfeita.
		 */
		@Test
		void shouldNotKeepTheStatusOrTheQuoteWhenTheOrderCannotBeSavedWhole() throws Exception {
			ServiceOrder before = order();

			mockMvc
				.perform(post(PATH + "/" + orderId + "/diagnosis/finish")
					.with(employee(UUID.randomUUID(), EmployeeRole.MECHANIC)))
				.andExpect(status().isConflict())
				.andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON));

			ServiceOrder after = order();
			assertThat(after.getStatus()).isEqualTo(ServiceOrderStatus.IN_DIAGNOSIS);
			assertThat(after.getDiagnosisFinishedAt()).isNull();
			assertThat(after.getQuote()).isEmpty();
			assertThat(after.getStatusHistory()).hasSameSizeAs(before.getStatusHistory());
			assertThat(after.getVersion()).isEqualTo(before.getVersion());
			expectNoEmailAndNoDomainEvent();
		}

	}

	/** Reprovação do orçamento: a liberação das reservas e a OS finalizada (ADR-0027). */
	@Nested
	class RejectQuote {

		private String decisionToken;

		@BeforeEach
		void orderAwaitingApproval() throws Exception {
			decisionToken = finishTheDiagnosis();
			clearInvocations(mailSender);
			applicationEvents.clear();
		}

		@Test
		void shouldKeepTheReservationsAndThePendingQuoteWhenTheRejectionFails() throws Exception {
			failRightAfterSavingTheOrder();

			decide("REJECTED").andExpect(status().isInternalServerError())
				.andExpect(content().contentTypeCompatibleWith(MediaType.TEXT_HTML));

			expectNothingChangedAwaitingApproval();
			// O estado ficou íntegro: o cliente consegue reprovar de novo
			reset(serviceOrderService);
			decide("REJECTED").andExpect(status().isSeeOther());
			expectStock(10, 0);
			assertThat(order().getStatus()).isEqualTo(ServiceOrderStatus.FINISHED);
		}

		@Test
		void shouldKeepTheReservationsWhenAnotherOperationChangedTheOrder() throws Exception {
			changeTheOrderConcurrentlyBeforeSavingIt();

			decide("REJECTED").andExpect(status().isConflict())
				.andExpect(content().contentTypeCompatibleWith(MediaType.TEXT_HTML));

			expectNothingChangedAwaitingApproval();
		}

		private ResultActions decide(String decision) throws Exception {
			return mockMvc.perform(post("/quote-decisions/" + decisionToken).param("decision", decision));
		}

		private void expectNothingChangedAwaitingApproval() throws Exception {
			expectStock(10, 2.5);
			ServiceOrder order = order();
			assertThat(order.getStatus()).isEqualTo(ServiceOrderStatus.AWAITING_APPROVAL);
			assertThat(order.getQuote().orElseThrow().getStatus()).isEqualTo(QuoteStatus.PENDING);
			assertThat(order.getInventoryItems()).singleElement()
				.satisfies(line -> assertThat(line.getUsageStatus()).isEqualTo(InventoryItemUsageStatus.RESERVED));
			assertThat(order.getFinishedAt()).isNull();
			expectNoEmailAndNoDomainEvent();
		}

	}

	/** Uso ou não da peça: a linha na OS e a baixa ou a liberação no estoque (issue #42, ADR-0009). */
	@Nested
	class DecideInventoryItemUsage {

		@BeforeEach
		void orderInProgress() throws Exception {
			startTheExecution();
		}

		@Test
		void shouldNotDeductTheStockWhenTheUsageFailsAfterSavingTheOrder() throws Exception {
			failRightAfterSavingTheOrder();

			useOil().andExpect(status().isInternalServerError())
				.andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON));

			expectNothingChangedInProgress();
			// O estado ficou íntegro: o mecânico consegue registrar o uso de novo
			reset(serviceOrderService);
			useOil().andExpect(status().isOk());
			expectStock(8, 0);
			// Só agora os fatos do uso são publicados, com a sobra da reserva liberada (ADR-0031)
			assertThat(applicationEvents.stream(PublishedDomainEvent.class))
				.<Class<?>>extracting(published -> published.getEvent().getClass())
				.containsExactly(InventoryItemUsed.class, StockDeducted.class, InventoryItemReservationReleased.class);
		}

		@Test
		void shouldNotDeductTheStockWhenAnotherOperationChangedTheOrder() throws Exception {
			changeTheOrderConcurrentlyBeforeSavingIt();

			useOil().andExpect(status().isConflict())
				.andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON));

			expectNothingChangedInProgress();
		}

		@Test
		void shouldKeepTheReservationWhenTheReleaseFailsAfterSavingTheOrder() throws Exception {
			failRightAfterSavingTheOrder();

			releaseOil().andExpect(status().isInternalServerError())
				.andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON));

			expectNothingChangedInProgress();
		}

		@Test
		void shouldKeepTheReservationWhenAnotherOperationChangedTheOrder() throws Exception {
			changeTheOrderConcurrentlyBeforeSavingIt();

			releaseOil().andExpect(status().isConflict())
				.andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON));

			expectNothingChangedInProgress();
		}

		private ResultActions useOil() throws Exception {
			return asMechanic(post(PATH + "/" + orderId + "/inventory-items/" + oilId + "/use"),
					"{\"quantity\": 2}");
		}

		private ResultActions releaseOil() throws Exception {
			return asMechanic(post(PATH + "/" + orderId + "/inventory-items/" + oilId + "/release"), null);
		}

	}

	/** Fim da execução: a liberação das reservas não usadas e a OS finalizada (ADR-0028). */
	@Nested
	class FinishExecution {

		@BeforeEach
		void orderInProgress() throws Exception {
			startTheExecution();
		}

		@Test
		void shouldKeepTheReservationsWhenFinishingTheExecutionFails() throws Exception {
			failRightAfterSavingTheOrder();

			finishTheExecution().andExpect(status().isInternalServerError())
				.andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON));

			expectNothingChangedInProgress();
		}

		@Test
		void shouldKeepTheReservationsWhenAnotherOperationChangedTheOrder() throws Exception {
			changeTheOrderConcurrentlyBeforeSavingIt();

			finishTheExecution().andExpect(status().isConflict())
				.andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON));

			expectNothingChangedInProgress();
		}

		private ResultActions finishTheExecution() throws Exception {
			return asMechanic(post(PATH + "/" + orderId + "/execution/finish"), null);
		}

	}

	private void expectNothingChangedInProgress() throws Exception {
		expectStock(10, 2.5);
		ServiceOrder order = order();
		assertThat(order.getStatus()).isEqualTo(ServiceOrderStatus.IN_PROGRESS);
		assertThat(order.getExecutionFinishedAt()).isNull();
		assertThat(order.getInventoryItems()).singleElement()
			.satisfies(line -> assertThat(line.getUsageStatus()).isEqualTo(InventoryItemUsageStatus.RESERVED));
		expectNoEmailAndNoDomainEvent();
	}

	/**
	 * O comando não terminou: nenhum e-mail saiu e nenhum evento de domínio foi publicado
	 * (ADR-0031), porque a publicação só acontece depois da gravação.
	 */
	private void expectNoEmailAndNoDomainEvent() {
		verify(mailSender, never()).send(any(SimpleMailMessage.class));
		assertThat(applicationEvents.stream(PublishedDomainEvent.class)).isEmpty();
	}

	/** A gravação da OS termina, e logo depois o comando falha, ainda dentro da transação. */
	private void failRightAfterSavingTheOrder() {
		applicationEvents.clear();
		doAnswer(invocation -> {
			invocation.callRealMethod();
			throw new IllegalStateException("Falha simulada depois de gravar a OS.");
		}).when(serviceOrderService).save(any());
	}

	/** Outra operação grava a OS entre a leitura e a gravação do comando. */
	private void changeTheOrderConcurrentlyBeforeSavingIt() {
		applicationEvents.clear();
		doAnswer(invocation -> {
			ServiceOrderTestFixtures.simulateConcurrentChange(jdbcClient, UUID.fromString(orderId));
			return invocation.callRealMethod();
		}).when(serviceOrderService).save(any());
	}

	private ResultActions reserveOil() throws Exception {
		return asMechanic(post(PATH + "/" + orderId + "/inventory-items"),
				"{\"inventoryItemId\": \"%s\", \"quantity\": 2.5}".formatted(oilId));
	}

	private void addOilChangeAndReserveOil() throws Exception {
		asMechanic(post(PATH + "/" + orderId + "/requested-repair-jobs"),
				"{\"repairJobId\": \"%s\"}".formatted(oilChangeId))
			.andExpect(status().isOk());
		reserveOil().andExpect(status().isOk());
	}

	/** Leva a OS a aguardando aprovação; devolve o token de decisão do e-mail do orçamento. */
	private String finishTheDiagnosis() throws Exception {
		addOilChangeAndReserveOil();
		asMechanic(post(PATH + "/" + orderId + "/diagnosis/finish"), null).andExpect(status().isOk());
		ArgumentCaptor<SimpleMailMessage> quoteEmail = ArgumentCaptor.forClass(SimpleMailMessage.class);
		verify(mailSender).send(quoteEmail.capture());
		Matcher link = APPROVE_LINK.matcher(quoteEmail.getValue().getText());
		assertThat(link.find()).isTrue();
		return link.group(1);
	}

	/** Leva a OS a em execução, com o orçamento aprovado, e esquece os e-mails e eventos até aqui. */
	private void startTheExecution() throws Exception {
		String decisionToken = finishTheDiagnosis();
		mockMvc.perform(post("/quote-decisions/" + decisionToken).param("decision", "APPROVED"))
			.andExpect(status().isSeeOther());
		asMechanic(post(PATH + "/" + orderId + "/execution/start"), null).andExpect(status().isOk());
		clearInvocations(mailSender);
		applicationEvents.clear();
	}

	private ServiceOrder order() {
		return serviceOrderRepository.findById(UUID.fromString(orderId)).orElseThrow();
	}

	private void expectStock(double onHand, double reserved) throws Exception {
		mockMvc.perform(get("/inventory-items/" + oilId).with(employee(mechanicId, EmployeeRole.MECHANIC)))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.onHandQuantity").value(onHand))
			.andExpect(jsonPath("$.reservedQuantity").value(reserved));
	}

	private ResultActions asMechanic(
			MockHttpServletRequestBuilder request, String body)
			throws Exception {
		request.with(employee(mechanicId, EmployeeRole.MECHANIC));
		if (body != null) {
			request.contentType(MediaType.APPLICATION_JSON).content(body);
		}
		return mockMvc.perform(request);
	}

	private static RequestPostProcessor employee(UUID employeeId, EmployeeRole role) {
		return jwt().jwt(token -> token.subject(employeeId.toString()).claim("role", role.name()));
	}

}
