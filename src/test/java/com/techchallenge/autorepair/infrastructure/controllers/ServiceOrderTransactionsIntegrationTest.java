package com.techchallenge.autorepair.infrastructure.controllers;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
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

import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.BrokenBarrierException;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import com.jayway.jsonpath.JsonPath;
import com.techchallenge.autorepair.core.domain.entities.InventoryItem;
import com.techchallenge.autorepair.core.domain.entities.ServiceOrder;
import com.techchallenge.autorepair.core.domain.entities.ServiceOrderInventoryItem;
import com.techchallenge.autorepair.core.domain.enums.EmployeeRole;
import com.techchallenge.autorepair.core.domain.enums.InventoryItemUsageStatus;
import com.techchallenge.autorepair.core.domain.enums.QuoteStatus;
import com.techchallenge.autorepair.core.domain.enums.ServiceOrderStatus;
import com.techchallenge.autorepair.core.domain.enums.UnitOfMeasure;
import com.techchallenge.autorepair.core.repositories.ServiceOrderRepository;
import com.techchallenge.autorepair.core.services.InventoryItemService;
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
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

/**
 * Atomicidade dos fluxos principais (issues #38 e #44, ADR-0024) de ponta a ponta, com banco real
 * (Testcontainers): uma falha no meio de um comando não deixa nada gravado pela metade.
 * <p>
 * A falha é injetada no {@link ServiceOrderService} real, embrulhado por um spy e ligado
 * só no teste que precisa: ou a gravação da OS termina e logo depois o comando falha, ou
 * outra operação muda a OS entre a leitura e a gravação (lock otimista). No fim do
 * diagnóstico, que grava um só agregado, a falha vem do próprio banco, no meio da gravação
 * da OS. O estoque também falha: outra operação muda a peça/insumo entre a leitura e a
 * gravação, ou duas OS disputam as mesmas peças ao mesmo tempo. Em todos os casos o teste confere, depois, que a OS e o estoque continuam como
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

	@MockitoSpyBean
	private InventoryItemService inventoryItemService;

	/** O provedor de e-mail é simulado: os testes conferem que nada foi enviado. */
	@MockitoBean
	private JavaMailSender mailSender;

	/** Os eventos publicados no teste, para conferir que um comando que falhou não publicou nada. */
	@Autowired
	private ApplicationEvents applicationEvents;

	private UUID attendantId;
	private UUID mechanicId;
	private UUID oilChangeId;
	private UUID oilId;
	private String orderId;

	@BeforeEach
	void customerVehicleCatalogAndStock() throws Exception {
		attendantId = ServiceOrderTestFixtures.insertAttendant(jdbcClient);
		mechanicId = ServiceOrderTestFixtures.insertMechanic(jdbcClient);
		oilChangeId = UUID.randomUUID();
		ServiceOrderTestFixtures.insertRepairJob(jdbcClient, oilChangeId);
		oilId = stockOf(10);
		orderId = openOrderOfANewCustomer();
	}

	/** Cadastra uma peça/insumo em litros com esta quantidade em mãos. */
	private UUID stockOf(int onHand) throws Exception {
		UUID itemId = UUID.randomUUID();
		ServiceOrderTestFixtures.insertInventoryItem(jdbcClient, itemId, UnitOfMeasure.LITER);
		addStock(itemId, onHand).andExpect(status().isOk());
		return itemId;
	}

	private String openOrderOfANewCustomer() throws Exception {
		String cpf = ServiceOrderTestFixtures.randomCpf();
		String plate = ServiceOrderTestFixtures.randomLicensePlate();
		UUID customerId = ServiceOrderTestFixtures.insertCustomer(jdbcClient, cpf);
		ServiceOrderTestFixtures.insertVehicle(jdbcClient, customerId, plate);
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
		return JsonPath.read(opened, "$.id");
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

	/**
	 * Em execução, com os 2,5 litros ainda reservados: uso da peça com a baixa no estoque, não
	 * uso com a liberação da reserva (ADR-0009) e fim da execução com a liberação do que não
	 * foi usado (ADR-0028).
	 */
	@Nested
	class InExecution {

		@BeforeEach
		void orderInProgress() throws Exception {
			approveAndStartTheExecution(orderId, finishTheDiagnosis());
			applicationEvents.clear();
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

		@Test
		void shouldNotDeductTheStockWhenRegisteringTheUsageFails() throws Exception {
			failRightAfterSavingTheOrder();

			useOil().andExpect(status().isInternalServerError())
				.andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON));

			expectNothingChangedInProgress();
			// O estado ficou íntegro: o mecânico consegue registrar o uso de novo
			reset(serviceOrderService);
			useOil().andExpect(status().isOk());
			expectStock(8, 0);
		}

		@Test
		void shouldNotDeductTheStockWhenAnotherOperationChangedTheOrder() throws Exception {
			changeTheOrderConcurrentlyBeforeSavingIt();

			useOil().andExpect(status().isConflict())
				.andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON));

			expectNothingChangedInProgress();
		}

		@Test
		void shouldKeepTheReservationWhenReleasingItFails() throws Exception {
			failRightAfterSavingTheOrder();

			releaseOil().andExpect(status().isInternalServerError())
				.andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON));

			expectNothingChangedInProgress();
		}

		@Test
		void shouldKeepTheReservationWhenAnotherOperationChangedTheOrderBeforeTheRelease() throws Exception {
			changeTheOrderConcurrentlyBeforeSavingIt();

			releaseOil().andExpect(status().isConflict())
				.andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON));

			expectNothingChangedInProgress();
		}

		/** O que uma OS não usou volta ao disponível e pode ser reservado por outra (ADR-0009). */
		@Test
		void shouldLetAnotherOrderReserveThePartThatWasNotUsed() throws Exception {
			String otherOrderId = openOrderOfANewCustomer();
			reserve(otherOrderId, oilId, 8).andExpect(status().isUnprocessableContent())
				.andExpect(jsonPath("$.requestedQuantity").value(8.0))
				.andExpect(jsonPath("$.availableQuantity").value(7.5));
			expectStock(10, 2.5);

			releaseOil().andExpect(status().isOk());

			reserve(otherOrderId, oilId, 8).andExpect(status().isOk());
			expectStock(10, 8);
		}

		private ResultActions useOil() throws Exception {
			return use(orderId, oilId);
		}

		private ResultActions releaseOil() throws Exception {
			return release(orderId, oilId);
		}

		private ResultActions finishTheExecution() throws Exception {
			return finishTheExecutionOf(orderId);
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

	}

	/**
	 * A falha vem do estoque (issue #44): uma entrada de estoque é gravada entre a leitura da
	 * peça/insumo e a gravação do comando. O comando é recusado por inteiro, e a entrada, que
	 * é de outra transação, permanece.
	 */
	@Nested
	class StockChangedByAnotherOperation {

		@Test
		void shouldNotAddThePartToTheOrder() throws Exception {
			addStockConcurrentlyBeforeSaving(oilId);

			expectUpdateConflict(reserveOil());

			expectStock(15, 0);
			ServiceOrder order = order();
			assertThat(order.getStatus()).isEqualTo(ServiceOrderStatus.RECEIVED);
			assertThat(order.getInventoryItems()).isEmpty();
			assertThat(order.getMechanicId()).isNull();
			expectNoEmailAndNoDomainEvent();
		}

		@Test
		void shouldNotRegisterTheUsage() throws Exception {
			startExecutionWith(orderId, oilId);
			addStockConcurrentlyBeforeSaving(oilId);

			expectUpdateConflict(use(orderId, oilId));

			expectStock(15, 2.5);
			expectOrderStillWithReservations(ServiceOrderStatus.IN_PROGRESS);
		}

		@Test
		void shouldNotReleaseTheReservation() throws Exception {
			startExecutionWith(orderId, oilId);
			addStockConcurrentlyBeforeSaving(oilId);

			expectUpdateConflict(release(orderId, oilId));

			expectStock(15, 2.5);
			expectOrderStillWithReservations(ServiceOrderStatus.IN_PROGRESS);
		}

		/** A primeira peça já tinha sido gravada quando a segunda é recusada: as duas voltam atrás. */
		@Test
		void shouldNotReleaseOnlyPartOfTheReservationsWhenFinishingTheExecution() throws Exception {
			List<UUID> parts = twoPartsInSavingOrder();
			startExecutionWith(orderId, parts.getFirst(), parts.getLast());
			addStockConcurrentlyBeforeSaving(parts.getLast());

			expectUpdateConflict(finishTheExecutionOf(orderId));

			verify(inventoryItemService).save(argThat(item -> item.getId().equals(parts.getFirst())));
			expectStock(parts.getFirst(), 10, 2.5);
			expectStock(parts.getLast(), 15, 2.5);
			expectOrderStillWithReservations(ServiceOrderStatus.IN_PROGRESS);
			// O estado ficou íntegro: o mecânico consegue finalizar de novo
			finishTheExecutionOf(orderId).andExpect(status().isOk());
			expectStock(parts.getFirst(), 10, 0);
			expectStock(parts.getLast(), 15, 0);
		}

		@Test
		void shouldNotReleaseOnlyPartOfTheReservationsWhenRejectingTheQuote() throws Exception {
			List<UUID> parts = twoPartsInSavingOrder();
			String decisionToken = finishTheDiagnosisWith(orderId, parts.getFirst(), parts.getLast());
			clearInvocations(mailSender);
			addStockConcurrentlyBeforeSaving(parts.getLast());

			mockMvc.perform(post("/quote-decisions/" + decisionToken).param("decision", "REJECTED"))
				.andExpect(status().isConflict())
				.andExpect(content().contentTypeCompatibleWith(MediaType.TEXT_HTML));

			verify(inventoryItemService).save(argThat(item -> item.getId().equals(parts.getFirst())));
			expectStock(parts.getFirst(), 10, 2.5);
			expectStock(parts.getLast(), 15, 2.5);
			expectOrderStillWithReservations(ServiceOrderStatus.AWAITING_APPROVAL);
			assertThat(order().getQuote().orElseThrow().getStatus()).isEqualTo(QuoteStatus.PENDING);
		}

		private void expectOrderStillWithReservations(ServiceOrderStatus status) {
			ServiceOrder order = order();
			assertThat(order.getStatus()).isEqualTo(status);
			assertThat(order.getInventoryItems()).isNotEmpty()
				.allSatisfy(line -> assertThat(line.getUsageStatus()).isEqualTo(InventoryItemUsageStatus.RESERVED));
			expectNoEmailAndNoDomainEvent();
		}

	}

	/**
	 * Duas requisições de verdade ao mesmo tempo, cada uma na sua transação, sobre as mesmas
	 * peças/insumos (issues #44, #45 e #48): as duas leem o estoque antes de qualquer uma gravar.
	 */
	@Nested
	class TwoRequestsSharingTheStock {

		private String otherOrderId;

		@BeforeEach
		void anotherOrder() throws Exception {
			otherOrderId = openOrderOfANewCustomer();
		}

		@Test
		void shouldReserveTheLastPartForOnlyOneOfTheOrders() throws Exception {
			UUID lastPart = stockOf(1);
			makeBothReadTheStockBeforeSavingIt();

			expectOneDoneAndOneRefused(atTheSameTime(() -> reserve(orderId, lastPart, 1).andReturn(),
					() -> reserve(otherOrderId, lastPart, 1).andReturn()));

			expectStock(lastPart, 1, 1);
			assertThat(Stream.of(order(orderId), order(otherOrderId))
				.flatMap(order -> order.getInventoryItems().stream())).hasSize(1);
			// Quem repete a operação vê que a peça acabou
			reset(inventoryItemService);
			String refused = order(orderId).getInventoryItems().isEmpty() ? orderId : otherOrderId;
			reserve(refused, lastPart, 1).andExpect(status().isUnprocessableContent())
				.andExpect(jsonPath("$.availableQuantity").value(0.0));
		}

		/** Nenhuma baixa se perde: a recusada não muda nada e, repetida, parte do estoque já baixado. */
		@Test
		void shouldNotLoseAnyDeductionWhenBothOrdersUseTheSamePart() throws Exception {
			startExecutionWith(orderId, oilId);
			startExecutionWith(otherOrderId, oilId);
			expectStock(10, 5);
			makeBothReadTheStockBeforeSavingIt();

			expectOneDoneAndOneRefused(
					atTheSameTime(() -> use(orderId, oilId).andReturn(), () -> use(otherOrderId, oilId).andReturn()));

			// Só a baixa de 2 e o fim da reserva de 2,5 da OS atendida
			expectStock(8, 2.5);
			reset(inventoryItemService);
			String refused = usageStatusOfTheOnlyPart(orderId) == InventoryItemUsageStatus.USED ? otherOrderId : orderId;
			assertThat(usageStatusOfTheOnlyPart(refused)).isEqualTo(InventoryItemUsageStatus.RESERVED);
			use(refused, oilId).andExpect(status().isOk());
			expectStock(6, 0);
			assertThat(usageStatusOfTheOnlyPart(refused)).isEqualTo(InventoryItemUsageStatus.USED);
		}

		/**
		 * As linhas estão em ordem inversa nas duas OS. Se o estoque fosse gravado nessa ordem,
		 * cada transação esperaria a outra e o banco cancelaria uma delas por deadlock. Com a
		 * ordem fixa, a segunda espera e é recusada pelo lock otimista (ADR-0024).
		 */
		@Test
		void shouldFinishBothOrdersWithoutDeadlockWhenTheyHaveTheSamePartsInOppositeOrder() throws Exception {
			List<UUID> parts = twoPartsInSavingOrder();
			startExecutionWith(orderId, parts.getFirst(), parts.getLast());
			startExecutionWith(otherOrderId, parts.getLast(), parts.getFirst());
			makeBothReadTheStockBeforeSavingIt();

			expectOneDoneAndOneRefused(atTheSameTime(() -> finishTheExecutionOf(orderId).andReturn(),
					() -> finishTheExecutionOf(otherOrderId).andReturn()));

			// Só as reservas da OS finalizada foram liberadas
			expectStock(parts.getFirst(), 10, 2.5);
			expectStock(parts.getLast(), 10, 2.5);
			reset(inventoryItemService);
			String refused = order(orderId).getStatus() == ServiceOrderStatus.FINISHED ? otherOrderId : orderId;
			assertThat(order(refused).getStatus()).isEqualTo(ServiceOrderStatus.IN_PROGRESS);
			finishTheExecutionOf(refused).andExpect(status().isOk());
			expectStock(parts.getFirst(), 10, 0);
			expectStock(parts.getLast(), 10, 0);
		}

		/** Nenhuma entrada se perde: a recusada, repetida, soma ao estoque já aumentado pela outra. */
		@Test
		void shouldNotLoseAnyStockEntryWhenTheSamePartReceivesTwo() throws Exception {
			makeBothReadTheStockBeforeSavingIt();

			List<MvcResult> results = atTheSameTime(() -> addStock(oilId, 5).andReturn(),
					() -> addStock(oilId, 3).andReturn());

			expectOneDoneAndOneRefused(results);
			boolean firstWasDone = results.getFirst().getResponse().getStatus() == 200;
			expectStock(firstWasDone ? 15 : 13, 0);
			reset(inventoryItemService);
			addStock(oilId, firstWasDone ? 3 : 5).andExpect(status().isOk());
			expectStock(18, 0);
		}

		private InventoryItemUsageStatus usageStatusOfTheOnlyPart(String serviceOrderId) {
			List<ServiceOrderInventoryItem> lines = order(serviceOrderId).getInventoryItems();
			assertThat(lines).hasSize(1);
			return lines.getFirst().getUsageStatus();
		}

		private void expectOneDoneAndOneRefused(List<MvcResult> results) {
			assertThat(results).extracting(result -> result.getResponse().getStatus())
				.containsExactlyInAnyOrder(200, 409);
			assertThat(results).filteredOn(result -> result.getResponse().getStatus() == 409)
				.singleElement()
				.satisfies(refused -> assertThat(refused.getResolvedException())
					.isInstanceOf(OptimisticLockingFailureException.class));
		}

		private List<MvcResult> atTheSameTime(Callable<MvcResult> one, Callable<MvcResult> other) throws Exception {
			try (ExecutorService executor = Executors.newFixedThreadPool(2)) {
				List<Future<MvcResult>> results = executor.invokeAll(List.of(one, other));
				return List.of(results.getFirst().get(), results.getLast().get());
			}
		}

		/**
		 * Cada requisição só grava o primeiro item depois que a outra também leu o estoque, e
		 * só passa ao seguinte depois que a outra gravou o dela ou, se a outra está esperando
		 * o lock deste mesmo item, depois de um segundo.
		 */
		private void makeBothReadTheStockBeforeSavingIt() {
			CyclicBarrier bothRead = new CyclicBarrier(2);
			CyclicBarrier bothSavedTheFirst = new CyclicBarrier(2);
			Set<Thread> requests = ConcurrentHashMap.newKeySet();
			doAnswer(invocation -> {
				if (!requests.add(Thread.currentThread())) {
					return invocation.callRealMethod();
				}
				bothRead.await(10, TimeUnit.SECONDS);
				Object saved = invocation.callRealMethod();
				try {
					bothSavedTheFirst.await(1, TimeUnit.SECONDS);
				}
				catch (TimeoutException | BrokenBarrierException ex) {
					// A outra requisição espera o lock do item que esta acabou de gravar
				}
				return saved;
			}).when(inventoryItemService).save(any());
		}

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

	/**
	 * Outra operação dá entrada em 5 unidades da peça/insumo entre a leitura e a gravação do
	 * comando. Ela roda em outra thread, com a própria transação, e por isso permanece mesmo
	 * quando o comando é desfeito.
	 */
	private void addStockConcurrentlyBeforeSaving(UUID itemId) {
		applicationEvents.clear();
		clearInvocations(inventoryItemService);
		AtomicBoolean changed = new AtomicBoolean();
		doAnswer(invocation -> {
			InventoryItem item = invocation.getArgument(0);
			if (item.getId().equals(itemId) && changed.compareAndSet(false, true)) {
				CompletableFuture.runAsync(() -> {
					try {
						addStock(itemId, 5).andExpect(status().isOk());
					}
					catch (Exception ex) {
						throw new IllegalStateException(ex);
					}
				}).get(10, TimeUnit.SECONDS);
			}
			return invocation.callRealMethod();
		}).when(inventoryItemService).save(any());
	}

	private static void expectUpdateConflict(ResultActions result) throws Exception {
		result.andExpect(status().isConflict())
			.andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
			.andExpect(jsonPath("$.title").value("Conflito de atualização"));
	}

	private ResultActions addStock(UUID itemId, int quantity) throws Exception {
		return asMechanic(post("/inventory-items/" + itemId + "/stock-entries"),
				"{\"quantity\": %d}".formatted(quantity));
	}

	/** Duas peças/insumos com 10 em mãos, na ordem em que o estoque é gravado (pelo id). */
	private List<UUID> twoPartsInSavingOrder() throws Exception {
		return Stream.of(stockOf(10), stockOf(10)).sorted(Comparator.naturalOrder()).toList();
	}

	private ResultActions reserveOil() throws Exception {
		return reserve(orderId, oilId, 2.5);
	}

	private ResultActions reserve(String serviceOrderId, UUID itemId, double quantity) throws Exception {
		return asMechanic(post(PATH + "/" + serviceOrderId + "/inventory-items"),
				"{\"inventoryItemId\": \"%s\", \"quantity\": %s}".formatted(itemId, quantity));
	}

	private ResultActions use(String serviceOrderId, UUID itemId) throws Exception {
		return asMechanic(post(PATH + "/" + serviceOrderId + "/inventory-items/" + itemId + "/usage"),
				"{\"usedQuantity\": 2}");
	}

	private ResultActions release(String serviceOrderId, UUID itemId) throws Exception {
		return asMechanic(post(PATH + "/" + serviceOrderId + "/inventory-items/" + itemId + "/release"), null);
	}

	private ResultActions finishTheExecutionOf(String serviceOrderId) throws Exception {
		return asMechanic(post(PATH + "/" + serviceOrderId + "/execution/finish"), null);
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
		return finishTheDiagnosisOf(orderId);
	}

	/** Reserva 2,5 de cada peça/insumo, nesta ordem, e finaliza o diagnóstico; devolve o token de decisão. */
	private String finishTheDiagnosisWith(String serviceOrderId, UUID... itemIds) throws Exception {
		for (UUID itemId : itemIds) {
			reserve(serviceOrderId, itemId, 2.5).andExpect(status().isOk());
		}
		return finishTheDiagnosisOf(serviceOrderId);
	}

	/** Leva a OS à execução, com 2,5 de cada peça/insumo reservados nesta ordem. */
	private void startExecutionWith(String serviceOrderId, UUID... itemIds) throws Exception {
		approveAndStartTheExecution(serviceOrderId, finishTheDiagnosisWith(serviceOrderId, itemIds));
	}

	private void approveAndStartTheExecution(String serviceOrderId, String decisionToken) throws Exception {
		mockMvc.perform(post("/quote-decisions/" + decisionToken).param("decision", "APPROVED"))
			.andExpect(status().isSeeOther());
		asMechanic(post(PATH + "/" + serviceOrderId + "/execution/start"), null).andExpect(status().isOk());
		clearInvocations(mailSender);
	}

	private String finishTheDiagnosisOf(String serviceOrderId) throws Exception {
		asMechanic(post(PATH + "/" + serviceOrderId + "/diagnosis/finish"), null).andExpect(status().isOk());
		ArgumentCaptor<SimpleMailMessage> quoteEmail = ArgumentCaptor.forClass(SimpleMailMessage.class);
		verify(mailSender).send(quoteEmail.capture());
		Matcher link = APPROVE_LINK.matcher(quoteEmail.getValue().getText());
		assertThat(link.find()).isTrue();
		return link.group(1);
	}

	private ServiceOrder order() {
		return order(orderId);
	}

	private ServiceOrder order(String serviceOrderId) {
		return serviceOrderRepository.findById(UUID.fromString(serviceOrderId)).orElseThrow();
	}

	private void expectStock(double onHand, double reserved) throws Exception {
		expectStock(oilId, onHand, reserved);
	}

	private void expectStock(UUID itemId, double onHand, double reserved) throws Exception {
		mockMvc.perform(get("/inventory-items/" + itemId).with(employee(mechanicId, EmployeeRole.MECHANIC)))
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
