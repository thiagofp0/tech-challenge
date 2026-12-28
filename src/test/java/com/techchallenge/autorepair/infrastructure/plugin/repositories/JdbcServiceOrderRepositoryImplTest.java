package com.techchallenge.autorepair.infrastructure.plugin.repositories;

import static com.techchallenge.autorepair.core.domain.entities.ServiceOrderTestBuilder.at;
import static com.techchallenge.autorepair.core.domain.entities.ServiceOrderTestBuilder.inStatus;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import com.techchallenge.autorepair.core.domain.base.query.pagination.Page;
import com.techchallenge.autorepair.core.domain.base.query.pagination.Pagination;
import com.techchallenge.autorepair.core.domain.entities.Quote;
import com.techchallenge.autorepair.core.domain.entities.ServiceOrder;
import com.techchallenge.autorepair.core.domain.entities.ServiceOrderInventoryItem;
import com.techchallenge.autorepair.core.domain.entities.ServiceOrderRepairJob;
import com.techchallenge.autorepair.core.domain.entities.ServiceOrderStatusChange;
import com.techchallenge.autorepair.core.domain.entities.ServiceOrderTestBuilder;
import com.techchallenge.autorepair.core.domain.enums.InventoryItemUsageStatus;
import com.techchallenge.autorepair.core.domain.enums.QuoteStatus;
import com.techchallenge.autorepair.core.domain.enums.ServiceOrderStatus;
import com.techchallenge.autorepair.core.domain.results.AverageExecutionTimeResult;
import com.techchallenge.autorepair.core.domain.results.ServiceOrderSummaryResult;
import com.techchallenge.autorepair.core.domain.valueobjects.Period;
import com.techchallenge.autorepair.infrastructure.plugin.config.database.PostgresTestcontainersConfig;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jdbc.test.autoconfigure.DataJdbcTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.jdbc.core.simple.JdbcClient;

/**
 * Persistência do agregado OS num PostgreSQL real (Testcontainers): a OS é gravada e lida
 * inteira, com serviços, peças/insumos e orçamento. Cada teste roda numa transação
 * desfeita no fim e cria o próprio cliente, veículo, mecânico, serviços e peças, porque
 * outros testes gravam no mesmo banco.
 */
@DataJdbcTest
@Import({ PostgresTestcontainersConfig.class, JdbcServiceOrderRepositoryImpl.class })
class JdbcServiceOrderRepositoryImplTest {

	/** Longe das datas dos outros testes, que gravam no mesmo banco. */
	private static final Period MARCH_2100 = new Period(LocalDate.of(2100, 3, 1), LocalDate.of(2100, 3, 31));
	private static final Period EVERY_DATE = new Period(null, null);

	@Autowired
	private JdbcServiceOrderRepositoryImpl repository;

	@Autowired
	private JdbcClient jdbcClient;

	private UUID orderId;
	private UUID customerId;
	private UUID vehicleId;
	private UUID mechanicId;

	@BeforeEach
	void newCustomerVehicleAndMechanic() {
		orderId = UUID.randomUUID();
		customerId = ServiceOrderTestFixtures.insertCustomer(jdbcClient);
		vehicleId = ServiceOrderTestFixtures.insertVehicle(jdbcClient, customerId);
		mechanicId = ServiceOrderTestFixtures.insertMechanic(jdbcClient);
	}

	@Test
	void shouldInsertAnOpenedOrderWithVersionZeroAndFindIt() {
		ServiceOrder opened = ServiceOrder.open(customerId, vehicleId, "Barulho ao frear", at(0), mechanicId);

		ServiceOrder saved = repository.save(opened);

		assertThat(saved.getVersion()).isZero();
		ServiceOrder found = repository.findById(opened.getId()).orElseThrow();
		assertThat(found).usingRecursiveComparison().isEqualTo(saved);
		assertThat(found.getStatus()).isEqualTo(ServiceOrderStatus.RECEIVED);
		assertThat(found.getNotes()).isEqualTo("Barulho ao frear");
		assertThat(found.getOpenedAt()).isEqualTo(at(0));
		assertThat(found.getRepairJobs()).isEmpty();
		assertThat(found.getInventoryItems()).isEmpty();
		assertThat(found.getQuote()).isEmpty();
	}

	@Test
	void shouldNotFindAnUnknownOrder() {
		assertThat(repository.findById(UUID.randomUUID())).isEmpty();
	}

	@ParameterizedTest
	@EnumSource(ServiceOrderStatus.class)
	void shouldSaveAndLoadTheWholeAggregateInEveryStatus(ServiceOrderStatus status) {
		ServiceOrder saved = repository.save(persistable(inStatus(status)).build());

		ServiceOrder found = repository.findById(orderId).orElseThrow();

		assertThat(found).usingRecursiveComparison().ignoringCollectionOrder().isEqualTo(saved);
	}

	@Test
	void shouldKeepTheRepairJobsTheInventoryItemsAndTheQuote() {
		repository.save(persistable(inStatus(ServiceOrderStatus.DELIVERED)).build());

		ServiceOrder found = repository.findById(orderId).orElseThrow();

		assertThat(found.getMechanicId()).isEqualTo(mechanicId);
		assertThat(found.getRequestedRepairJobs()).extracting(ServiceOrderRepairJob::getName)
			.containsExactly("Troca de óleo");
		assertThat(found.getUnrequestedRepairJobs())
			.extracting(ServiceOrderRepairJob::getName, ServiceOrderRepairJob::getQuantity)
			.containsExactly(tuple("Alinhamento", 2));
		ServiceOrderInventoryItem item = found.getInventoryItems().getFirst();
		assertThat(item.getUsageStatus()).isEqualTo(InventoryItemUsageStatus.USED);
		assertThat(item.getUsedQuantity()).isEqualTo(item.getReservedQuantity());
		Quote quote = found.getQuote().orElseThrow();
		assertThat(quote.getStatus()).isEqualTo(QuoteStatus.APPROVED);
		assertThat(quote.getTotalAmount().amount()).isEqualByComparingTo("484.75");
		assertThat(found.getExecutionStartedAt()).isEqualTo(at(4));
		assertThat(found.getExecutionFinishedAt()).isEqualTo(at(5));
		assertThat(found.getDeliveredAt()).isEqualTo(at(7));
	}

	@Test
	void shouldStoreTheQuoteTotalAmount() {
		repository.save(persistable(inStatus(ServiceOrderStatus.AWAITING_APPROVAL)).build());

		assertThat(jdbcClient.sql(SqlFiles.load(getClass(), "sql/find_fixture_quote_total_amount.sql"))
			.param("serviceOrderId", orderId)
			.query(BigDecimal.class)
			.single()).isEqualByComparingTo("484.75");
	}

	@Test
	void shouldUpdateTheOrderAndReplaceItsItemsIncrementingTheVersion() {
		ServiceOrderTestBuilder diagnosis = persistable(inStatus(ServiceOrderStatus.IN_DIAGNOSIS));
		ServiceOrder inDiagnosis = repository.save(diagnosis.build());
		ServiceOrderTestBuilder rejected = inStatus(ServiceOrderStatus.FINISHED, QuoteStatus.REJECTED).id(orderId)
			.openedBy(mechanicId)
			.customerId(customerId)
			.vehicleId(vehicleId)
			.mechanicId(mechanicId)
			.repairJobs(diagnosis.repairJobs().subList(0, 1))
			.inventoryItems(diagnosis.inventoryItems().stream().map(ServiceOrderTestBuilder::releasedItem).toList())
			.version(inDiagnosis.getVersion());

		ServiceOrder finished = repository.save(keepingRecordedTransitions(inDiagnosis, rejected.build()));

		assertThat(finished.getVersion()).isEqualTo(1L);
		ServiceOrder found = repository.findById(orderId).orElseThrow();
		assertThat(found).usingRecursiveComparison().ignoringCollectionOrder().isEqualTo(finished);
		assertThat(found.getRepairJobs()).hasSize(1);
		assertThat(found.getInventoryItems()).allMatch(item -> item.getUsageStatus() == InventoryItemUsageStatus.RELEASED);
		assertThat(found.getQuote()).get().extracting(Quote::getStatus).isEqualTo(QuoteStatus.REJECTED);
	}

	@Test
	void shouldUpdateAnExistingQuote() {
		ServiceOrder awaiting = repository.save(persistable(inStatus(ServiceOrderStatus.AWAITING_APPROVAL)).build());
		ServiceOrder approved = new ServiceOrder(awaiting.getId(), awaiting.getCustomerId(), awaiting.getVehicleId(),
				awaiting.getMechanicId(), awaiting.getStatus(), awaiting.getNotes(), awaiting.getOpenedAt(),
				awaiting.getDiagnosisStartedAt(), awaiting.getDiagnosisFinishedAt(), null, null, null, null,
				awaiting.getRepairJobs(), awaiting.getInventoryItems(), approvedVersionOf(awaiting.getQuote().orElseThrow()),
				awaiting.getStatusHistory(), awaiting.getVersion());

		repository.save(approved);

		ServiceOrder found = repository.findById(orderId).orElseThrow();
		Quote quote = found.getQuote().orElseThrow();
		assertThat(quote.getStatus()).isEqualTo(QuoteStatus.APPROVED);
		assertThat(quote.getDecidedAt()).isEqualTo(at(3));
		assertThat(found.getStatusHistory()).isEqualTo(awaiting.getStatusHistory());
	}

	@Test
	void shouldKeepTheStatusHistoryWithTheEmployeeOfEachTransitionInTheOrderOfTheFlow() {
		ServiceOrder saved = repository.save(persistable(inStatus(ServiceOrderStatus.DELIVERED)).build());

		ServiceOrder found = repository.findById(orderId).orElseThrow();

		assertThat(found.getStatusHistory())
			.extracting(ServiceOrderStatusChange::getId, ServiceOrderStatusChange::getFromStatus,
					ServiceOrderStatusChange::getToStatus, ServiceOrderStatusChange::getChangedAt,
					ServiceOrderStatusChange::getChangedBy)
			.containsExactly(
					tuple(saved.getStatusHistory().get(0).getId(), null, ServiceOrderStatus.RECEIVED, at(0), mechanicId),
					tuple(saved.getStatusHistory().get(1).getId(), ServiceOrderStatus.RECEIVED,
							ServiceOrderStatus.IN_DIAGNOSIS, saved.getDiagnosisStartedAt(), mechanicId),
					tuple(saved.getStatusHistory().get(2).getId(), ServiceOrderStatus.IN_DIAGNOSIS,
							ServiceOrderStatus.AWAITING_APPROVAL, saved.getDiagnosisFinishedAt(), mechanicId),
					tuple(saved.getStatusHistory().get(3).getId(), ServiceOrderStatus.AWAITING_APPROVAL,
							ServiceOrderStatus.IN_PROGRESS, saved.getExecutionStartedAt(), mechanicId),
					tuple(saved.getStatusHistory().get(4).getId(), ServiceOrderStatus.IN_PROGRESS,
							ServiceOrderStatus.FINISHED, saved.getFinishedAt(), mechanicId),
					tuple(saved.getStatusHistory().get(5).getId(), ServiceOrderStatus.FINISHED,
							ServiceOrderStatus.DELIVERED, saved.getDeliveredAt(), mechanicId));
	}

	@Test
	void shouldOnlyAddTheNewTransitionsWhenTheOrderIsSavedAgain() {
		ServiceOrderTestBuilder diagnosis = persistable(inStatus(ServiceOrderStatus.IN_DIAGNOSIS));
		ServiceOrder inDiagnosis = repository.save(diagnosis.build());
		ServiceOrder rejected = keepingRecordedTransitions(inDiagnosis,
				inStatus(ServiceOrderStatus.FINISHED, QuoteStatus.REJECTED).id(orderId)
					.openedBy(mechanicId)
					.customerId(customerId)
					.vehicleId(vehicleId)
					.mechanicId(mechanicId)
					.repairJobs(diagnosis.repairJobs())
					.inventoryItems(
							diagnosis.inventoryItems().stream().map(ServiceOrderTestBuilder::releasedItem).toList())
					.version(inDiagnosis.getVersion())
					.build());

		repository.save(rejected);

		List<ServiceOrderStatusChange> history = repository.findById(orderId).orElseThrow().getStatusHistory();
		assertThat(history).extracting(ServiceOrderStatusChange::getToStatus)
			.containsExactly(ServiceOrderStatus.RECEIVED, ServiceOrderStatus.IN_DIAGNOSIS,
					ServiceOrderStatus.AWAITING_APPROVAL, ServiceOrderStatus.FINISHED);
		assertThat(history.subList(0, 2)).isEqualTo(inDiagnosis.getStatusHistory());
		assertThat(history.getLast().getChangedBy()).as("a reprovação é feita pelo cliente").isNull();
	}

	@Test
	void shouldStoreTheDecisionTokenHashAndKeepItWhenTheOrderIsSavedAgain() {
		ServiceOrder awaiting = repository.save(persistable(inStatus(ServiceOrderStatus.AWAITING_APPROVAL)).build());
		String hash = "a".repeat(64);

		repository.saveQuoteDecisionTokenHash(orderId, hash);
		repository.save(withNotes(awaiting, "Cliente avisado por telefone"));

		assertThat(decisionTokenHash()).isEqualTo(hash);
	}

	@Test
	void shouldReplaceThePreviousDecisionTokenHash() {
		repository.save(persistable(inStatus(ServiceOrderStatus.AWAITING_APPROVAL)).build());
		repository.saveQuoteDecisionTokenHash(orderId, "a".repeat(64));

		repository.saveQuoteDecisionTokenHash(orderId, "b".repeat(64));

		assertThat(decisionTokenHash()).isEqualTo("b".repeat(64));
	}

	@Test
	void shouldNotStoreADecisionTokenHashForAnOrderWithoutQuote() {
		repository.save(persistable(inStatus(ServiceOrderStatus.IN_DIAGNOSIS)).build());

		assertThatThrownBy(() -> repository.saveQuoteDecisionTokenHash(orderId, "a".repeat(64)))
			.isInstanceOf(IllegalStateException.class);
	}

	@Test
	void shouldFindTheOrderByItsQuoteDecisionTokenHash() {
		repository.save(persistable(inStatus(ServiceOrderStatus.AWAITING_APPROVAL)).build());
		repository.saveQuoteDecisionTokenHash(orderId, "a".repeat(64));

		assertThat(repository.findIdByQuoteDecisionTokenHash("a".repeat(64))).contains(orderId);
	}

	@Test
	void shouldNotFindAnOrderByAnUnknownQuoteDecisionTokenHash() {
		repository.save(persistable(inStatus(ServiceOrderStatus.AWAITING_APPROVAL)).build());
		repository.saveQuoteDecisionTokenHash(orderId, "a".repeat(64));

		assertThat(repository.findIdByQuoteDecisionTokenHash("b".repeat(64))).isEmpty();
	}

	private String decisionTokenHash() {
		return ServiceOrderTestFixtures.quoteDecisionTokenHash(jdbcClient, orderId);
	}

	@Test
	void shouldNotSaveAnOrderChangedByAnotherOperation() {
		ServiceOrder saved = repository.save(ServiceOrder.open(customerId, vehicleId, "Antes", at(0), mechanicId));
		ServiceOrder first = withNotes(saved, "Primeira alteração");
		ServiceOrder stale = withNotes(saved, "Alteração com versão antiga");
		repository.save(first);

		assertThatThrownBy(() -> repository.save(stale)).isInstanceOf(OptimisticLockingFailureException.class);

		assertThat(repository.findById(saved.getId()).orElseThrow().getNotes()).isEqualTo("Primeira alteração");
	}

	@Test
	void shouldTellWhetherTheVehicleHasAnOpenOrder() {
		assertThat(repository.hasOpenServiceOrder(vehicleId)).isFalse();

		repository.save(ServiceOrder.open(customerId, vehicleId, null, at(0), mechanicId));

		assertThat(repository.hasOpenServiceOrder(vehicleId)).isTrue();
	}

	@Test
	void shouldNotCountADeliveredOrderAsOpen() {
		repository.save(persistable(inStatus(ServiceOrderStatus.DELIVERED)).build());

		assertThat(repository.hasOpenServiceOrder(vehicleId)).isFalse();
	}

	@Test
	void shouldOpenANewOrderForAVehicleWhoseLastOrderWasDelivered() {
		repository.save(persistable(inStatus(ServiceOrderStatus.DELIVERED)).build());

		repository.save(ServiceOrder.open(customerId, vehicleId, null, at(8), mechanicId));

		assertThat(repository.hasOpenServiceOrder(vehicleId)).isTrue();
	}

	@Test
	void shouldRefuseASecondOpenOrderForTheSameVehicle() {
		repository.save(ServiceOrder.open(customerId, vehicleId, "Primeira", at(0), mechanicId));

		assertThatThrownBy(() -> repository.save(ServiceOrder.open(customerId, vehicleId, "Segunda", at(1), mechanicId)))
			.isInstanceOf(DataIntegrityViolationException.class)
			.hasMessageContaining("uq_service_order_open_vehicle");
	}

	@Test
	void shouldListTheOrdersOfTheCustomerFromTheOldestToTheNewest() {
		UUID secondVehicle = ServiceOrderTestFixtures.insertVehicle(jdbcClient, customerId);
		UUID thirdVehicle = ServiceOrderTestFixtures.insertVehicle(jdbcClient, customerId);
		ServiceOrder newest = repository.save(ServiceOrder.open(customerId, vehicleId, null, at(2), mechanicId));
		ServiceOrder oldest = repository.save(ServiceOrder.open(customerId, secondVehicle, null, at(0), mechanicId));
		ServiceOrder middle = repository.save(ServiceOrder.open(customerId, thirdVehicle, null, at(1), mechanicId));

		Page<ServiceOrderSummaryResult> page = repository.search(Set.of(), customerId, null, new Pagination(0, 20));

		assertThat(page.items()).extracting(ServiceOrderSummaryResult::id)
			.containsExactly(oldest.getId(), middle.getId(), newest.getId());
		assertThat(page.totalItems()).isEqualTo(3);
		assertThat(page.items().getFirst()).satisfies(summary -> {
			assertThat(summary.status()).isEqualTo(ServiceOrderStatus.RECEIVED);
			assertThat(summary.customerId()).isEqualTo(customerId);
			assertThat(summary.customerName()).isEqualTo("Cliente de Teste");
			assertThat(summary.vehicleId()).isEqualTo(secondVehicle);
			assertThat(summary.licensePlate()).isNotNull();
			assertThat(summary.mechanicId()).isNull();
			assertThat(summary.openedAt()).isEqualTo(at(0));
			assertThat(summary.quoteTotalAmount()).isNull();
		});
	}

	@Test
	void shouldFindTheWholeOrdersOfTheCustomerVehicleFromTheNewestToTheOldest() {
		ServiceOrder delivered = repository.save(persistable(inStatus(ServiceOrderStatus.DELIVERED)).build());
		ServiceOrder received = repository.save(ServiceOrder.open(customerId, vehicleId, null, at(20), mechanicId));
		UUID otherVehicle = ServiceOrderTestFixtures.insertVehicle(jdbcClient, customerId);
		repository.save(ServiceOrder.open(customerId, otherVehicle, null, at(21), mechanicId));

		List<ServiceOrder> orders = repository.findByCustomerAndVehicle(customerId, vehicleId);

		assertThat(orders).extracting(ServiceOrder::getId).containsExactly(received.getId(), delivered.getId());
		assertThat(orders.getLast()).usingRecursiveComparison().isEqualTo(repository.findById(delivered.getId()).orElseThrow());
		assertThat(orders.getLast().getQuote()).isPresent();
		assertThat(orders.getLast().getStatusHistory()).isNotEmpty();
	}

	@Test
	void shouldNotFindTheOrdersOfAnotherOwnerOfTheVehicle() {
		// Depois de uma transferência, a OS continua com o cliente atendido nela
		ServiceOrder ofThePreviousOwner = repository
			.save(persistable(inStatus(ServiceOrderStatus.DELIVERED)).build());
		UUID newOwner = ServiceOrderTestFixtures.insertCustomer(jdbcClient);
		ServiceOrder ofTheNewOwner = repository.save(ServiceOrder.open(newOwner, vehicleId, null, at(20), mechanicId));

		assertThat(repository.findByCustomerAndVehicle(newOwner, vehicleId)).extracting(ServiceOrder::getId)
			.containsExactly(ofTheNewOwner.getId());
		assertThat(repository.findByCustomerAndVehicle(customerId, vehicleId)).extracting(ServiceOrder::getId)
			.containsExactly(ofThePreviousOwner.getId());
		assertThat(repository.findByCustomerAndVehicle(newOwner, UUID.randomUUID())).isEmpty();
	}

	@Test
	void shouldFilterTheListingByStatusAndVehicle() {
		repository.save(persistable(inStatus(ServiceOrderStatus.DELIVERED)).build());
		ServiceOrder received = repository.save(ServiceOrder.open(customerId, vehicleId, null, at(8), mechanicId));
		Pagination firstPage = new Pagination(0, 20);

		assertThat(repository.search(Set.of(ServiceOrderStatus.RECEIVED), null, vehicleId, firstPage).items())
			.extracting(ServiceOrderSummaryResult::id)
			.containsExactly(received.getId());
		assertThat(repository.search(Set.of(ServiceOrderStatus.DELIVERED, ServiceOrderStatus.FINISHED), customerId,
				vehicleId, firstPage)
			.items()).singleElement().satisfies(delivered -> {
				assertThat(delivered.id()).isEqualTo(orderId);
				assertThat(delivered.mechanicId()).isEqualTo(mechanicId);
				assertThat(delivered.quoteTotalAmount().amount()).isEqualByComparingTo("484.75");
			});
		assertThat(repository.search(Set.of(), null, vehicleId, firstPage).totalItems()).isEqualTo(2);
		assertThat(repository.search(Set.of(ServiceOrderStatus.IN_PROGRESS), null, vehicleId, firstPage).items())
			.isEmpty();
	}

	@Test
	void shouldPageTheListingAndCountEveryOrder() {
		for (int hour = 0; hour < 3; hour++) {
			UUID vehicle = ServiceOrderTestFixtures.insertVehicle(jdbcClient, customerId);
			repository.save(ServiceOrder.open(customerId, vehicle, null, at(hour), mechanicId));
		}

		Page<ServiceOrderSummaryResult> secondPage = repository.search(Set.of(), customerId, null, new Pagination(1, 2));

		assertThat(secondPage.items()).singleElement()
			.satisfies(summary -> assertThat(summary.openedAt()).isEqualTo(at(2)));
		assertThat(secondPage.totalItems()).isEqualTo(3);
		assertThat(secondPage.totalPages()).isEqualTo(2);
	}

	@Test
	void shouldAverageTheExecutionTimeOfFinishedAndDeliveredOrders() {
		saveExecuted(ServiceOrderStatus.FINISHED, "2100-03-10T12:00:00Z", Duration.ofHours(1));
		saveExecuted(ServiceOrderStatus.DELIVERED, "2100-03-20T12:00:00Z", Duration.ofHours(26));

		assertThat(repository.calculateAverageExecutionTime(MARCH_2100))
			.isEqualTo(new AverageExecutionTimeResult(Duration.ofMinutes(13 * 60 + 30), 2));
	}

	@Test
	void shouldRoundTheAverageExecutionTimeToSeconds() {
		saveExecuted(ServiceOrderStatus.FINISHED, "2100-03-10T12:00:00Z", Duration.ofSeconds(10));
		saveExecuted(ServiceOrderStatus.FINISHED, "2100-03-11T12:00:00Z", Duration.ofSeconds(10));
		saveExecuted(ServiceOrderStatus.FINISHED, "2100-03-12T12:00:00Z", Duration.ofSeconds(12));

		assertThat(repository.calculateAverageExecutionTime(MARCH_2100))
			.isEqualTo(new AverageExecutionTimeResult(Duration.ofSeconds(11), 3));
	}

	/** Os dias são os da oficina: março começa e termina às 03:00 UTC. */
	@Test
	void shouldOnlyAverageTheExecutionsFinishedInThePeriod() {
		saveExecuted(ServiceOrderStatus.FINISHED, "2100-03-01T02:59:59Z", Duration.ofHours(10));
		saveExecuted(ServiceOrderStatus.FINISHED, "2100-03-01T03:00:00Z", Duration.ofHours(2));
		saveExecuted(ServiceOrderStatus.FINISHED, "2100-04-01T02:59:59Z", Duration.ofHours(4));
		saveExecuted(ServiceOrderStatus.FINISHED, "2100-04-01T03:00:00Z", Duration.ofHours(10));

		assertThat(repository.calculateAverageExecutionTime(MARCH_2100))
			.isEqualTo(new AverageExecutionTimeResult(Duration.ofHours(3), 2));
	}

	/** Sem uma das datas, podem entrar OS gravadas por outros testes: só a diferença importa. */
	@Test
	void shouldLeaveThePeriodOpenOnTheSideWithoutADate() {
		Period sinceMarch = new Period(MARCH_2100.startDate(), null);
		Period untilMarch = new Period(null, MARCH_2100.endDate());
		long sinceMarchBefore = executedOrders(sinceMarch);
		long untilMarchBefore = executedOrders(untilMarch);
		long everyDateBefore = executedOrders(EVERY_DATE);
		saveExecuted(ServiceOrderStatus.FINISHED, "2100-02-10T12:00:00Z", Duration.ofHours(1));
		saveExecuted(ServiceOrderStatus.FINISHED, "2100-04-10T12:00:00Z", Duration.ofHours(1));

		assertThat(executedOrders(sinceMarch)).isEqualTo(sinceMarchBefore + 1);
		assertThat(executedOrders(untilMarch)).isEqualTo(untilMarchBefore + 1);
		assertThat(executedOrders(EVERY_DATE)).isEqualTo(everyDateBefore + 2);
	}

	@ParameterizedTest
	@CsvSource({ "IN_PROGRESS, APPROVED", "FINISHED, REJECTED", "DELIVERED, REJECTED" })
	void shouldNotAverageOrdersWithoutAFinishedExecution(ServiceOrderStatus status, QuoteStatus decision) {
		long before = executedOrders(EVERY_DATE);

		repository.save(persistable(inStatus(status, decision)).build());

		assertThat(executedOrders(EVERY_DATE)).isEqualTo(before);
	}

	@Test
	void shouldHaveNoAverageExecutionTimeWithoutOrdersInThePeriod() {
		assertThat(repository.calculateAverageExecutionTime(MARCH_2100))
			.isEqualTo(new AverageExecutionTimeResult(null, 0));
	}

	private long executedOrders(Period period) {
		return repository.calculateAverageExecutionTime(period).serviceOrderCount();
	}

	/** Grava uma OS nova, de outro veículo, com a execução terminada no momento informado. */
	private void saveExecuted(ServiceOrderStatus status, String executionFinishedAt, Duration executionTime) {
		orderId = UUID.randomUUID();
		vehicleId = ServiceOrderTestFixtures.insertVehicle(jdbcClient, customerId);
		Instant finishedAt = Instant.parse(executionFinishedAt);
		ServiceOrderTestBuilder executed = inStatus(status).executionStartedAt(finishedAt.minus(executionTime))
			.executionFinishedAt(finishedAt)
			.finishedAt(finishedAt);
		if (status == ServiceOrderStatus.DELIVERED) {
			executed.deliveredAt(finishedAt.plus(Duration.ofHours(1)));
		}
		repository.save(persistable(executed).build());
	}

	/**
	 * Usa o cliente, o veículo e o mecânico do teste e grava no banco o catálogo e o
	 * estoque referenciados pelas linhas da OS.
	 */
	private ServiceOrderTestBuilder persistable(ServiceOrderTestBuilder builder) {
		builder.id(orderId).customerId(customerId).vehicleId(vehicleId).openedBy(mechanicId);
		if (builder.build().getMechanicId() != null) {
			builder.mechanicId(mechanicId);
		}
		builder.repairJobs()
			.forEach(job -> ServiceOrderTestFixtures.insertRepairJob(jdbcClient, job.getRepairJobId()));
		builder.inventoryItems()
			.forEach(item -> ServiceOrderTestFixtures.insertInventoryItem(jdbcClient, item.getInventoryItemId()));
		return builder;
	}

	private static Quote approvedVersionOf(Quote quote) {
		return new Quote(quote.getServiceOrderId(), quote.getServicesTotal(), quote.getPartsTotal(),
				QuoteStatus.APPROVED, quote.getGeneratedAt(), at(3));
	}

	/** A mesma OS, em qualquer status, só com as observações trocadas. */
	private static ServiceOrder withNotes(ServiceOrder order, String notes) {
		return new ServiceOrder(order.getId(), order.getCustomerId(), order.getVehicleId(), order.getMechanicId(),
				order.getStatus(), notes, order.getOpenedAt(), order.getDiagnosisStartedAt(),
				order.getDiagnosisFinishedAt(), order.getExecutionStartedAt(), order.getExecutionFinishedAt(),
				order.getFinishedAt(), order.getDeliveredAt(), order.getRepairJobs(), order.getInventoryItems(),
				order.getQuote().orElse(null), order.getStatusHistory(), order.getVersion());
	}

	/**
	 * A OS seguinte com as transições já gravadas da anterior, como a Application faz: o
	 * histórico só ganha linhas, e as que já existem mantêm o id.
	 */
	private static ServiceOrder keepingRecordedTransitions(ServiceOrder recorded, ServiceOrder next) {
		List<ServiceOrderStatusChange> history = new ArrayList<>(recorded.getStatusHistory());
		next.getStatusHistory()
			.stream()
			.filter(change -> recorded.getStatusHistory()
				.stream()
				.noneMatch(old -> old.getToStatus() == change.getToStatus()))
			.forEach(history::add);
		return new ServiceOrder(next.getId(), next.getCustomerId(), next.getVehicleId(), next.getMechanicId(),
				next.getStatus(), next.getNotes(), next.getOpenedAt(), next.getDiagnosisStartedAt(),
				next.getDiagnosisFinishedAt(), next.getExecutionStartedAt(), next.getExecutionFinishedAt(),
				next.getFinishedAt(), next.getDeliveredAt(), next.getRepairJobs(), next.getInventoryItems(),
				next.getQuote().orElse(null), history, next.getVersion());
	}

}
