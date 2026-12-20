package com.techchallenge.autorepair.infrastructure.plugin.repositories;

import static com.techchallenge.autorepair.core.domain.entities.ServiceOrderTestBuilder.at;
import static com.techchallenge.autorepair.core.domain.entities.ServiceOrderTestBuilder.inStatus;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;

import java.math.BigDecimal;
import java.util.UUID;

import com.techchallenge.autorepair.core.domain.entities.Quote;
import com.techchallenge.autorepair.core.domain.entities.ServiceOrder;
import com.techchallenge.autorepair.core.domain.entities.ServiceOrderInventoryItem;
import com.techchallenge.autorepair.core.domain.entities.ServiceOrderRepairJob;
import com.techchallenge.autorepair.core.domain.entities.ServiceOrderTestBuilder;
import com.techchallenge.autorepair.core.domain.enums.InventoryItemUsageStatus;
import com.techchallenge.autorepair.core.domain.enums.QuoteStatus;
import com.techchallenge.autorepair.core.domain.enums.ServiceOrderStatus;
import com.techchallenge.autorepair.infrastructure.plugin.config.database.PostgresTestcontainersConfig;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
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
		ServiceOrder opened = ServiceOrder.open(customerId, vehicleId, "Barulho ao frear", at(0));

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
			.customerId(customerId)
			.vehicleId(vehicleId)
			.mechanicId(mechanicId)
			.repairJobs(diagnosis.repairJobs().subList(0, 1))
			.inventoryItems(diagnosis.inventoryItems().stream().map(ServiceOrderTestBuilder::releasedItem).toList())
			.version(inDiagnosis.getVersion());

		ServiceOrder finished = repository.save(rejected.build());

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
				awaiting.getVersion());

		repository.save(approved);

		Quote quote = repository.findById(orderId).orElseThrow().getQuote().orElseThrow();
		assertThat(quote.getStatus()).isEqualTo(QuoteStatus.APPROVED);
		assertThat(quote.getDecidedAt()).isEqualTo(at(3));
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
		ServiceOrder saved = repository.save(ServiceOrder.open(customerId, vehicleId, "Antes", at(0)));
		ServiceOrder first = withNotes(saved, "Primeira alteração");
		ServiceOrder stale = withNotes(saved, "Alteração com versão antiga");
		repository.save(first);

		assertThatThrownBy(() -> repository.save(stale)).isInstanceOf(OptimisticLockingFailureException.class);

		assertThat(repository.findById(saved.getId()).orElseThrow().getNotes()).isEqualTo("Primeira alteração");
	}

	@Test
	void shouldTellWhetherTheVehicleHasAnOpenOrder() {
		assertThat(repository.hasOpenServiceOrder(vehicleId)).isFalse();

		repository.save(ServiceOrder.open(customerId, vehicleId, null, at(0)));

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

		repository.save(ServiceOrder.open(customerId, vehicleId, null, at(8)));

		assertThat(repository.hasOpenServiceOrder(vehicleId)).isTrue();
	}

	@Test
	void shouldRefuseASecondOpenOrderForTheSameVehicle() {
		repository.save(ServiceOrder.open(customerId, vehicleId, "Primeira", at(0)));

		assertThatThrownBy(() -> repository.save(ServiceOrder.open(customerId, vehicleId, "Segunda", at(1))))
			.isInstanceOf(DataIntegrityViolationException.class)
			.hasMessageContaining("uq_service_order_open_vehicle");
	}

	/**
	 * Usa o cliente, o veículo e o mecânico do teste e grava no banco o catálogo e o
	 * estoque referenciados pelas linhas da OS.
	 */
	private ServiceOrderTestBuilder persistable(ServiceOrderTestBuilder builder) {
		builder.id(orderId).customerId(customerId).vehicleId(vehicleId);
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
				order.getQuote().orElse(null), order.getVersion());
	}

}
