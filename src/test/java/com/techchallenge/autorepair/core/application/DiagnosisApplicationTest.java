package com.techchallenge.autorepair.core.application;

import static com.techchallenge.autorepair.core.application.ServiceOrderCommandAssertions.assertInvalidTransition;
import static com.techchallenge.autorepair.core.application.ServiceOrderCommandAssertions.assertTransitionAdded;
import static com.techchallenge.autorepair.core.application.ServiceOrderCommandAssertions.publishedEvents;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;

import com.techchallenge.autorepair.core.domain.commands.serviceorder.AddInventoryItemCommand;
import com.techchallenge.autorepair.core.domain.commands.serviceorder.AddRequestedRepairJobCommand;
import com.techchallenge.autorepair.core.domain.commands.serviceorder.AddUnrequestedRepairJobCommand;
import com.techchallenge.autorepair.core.domain.commands.serviceorder.FinishDiagnosisCommand;
import com.techchallenge.autorepair.core.domain.entities.InventoryItem;
import com.techchallenge.autorepair.core.domain.entities.RepairJob;
import com.techchallenge.autorepair.core.domain.entities.ServiceOrder;
import com.techchallenge.autorepair.core.domain.entities.ServiceOrderInventoryItem;
import com.techchallenge.autorepair.core.domain.entities.ServiceOrderRepairJob;
import com.techchallenge.autorepair.core.domain.entities.ServiceOrderTestBuilder;
import com.techchallenge.autorepair.core.domain.enums.InventoryItemType;
import com.techchallenge.autorepair.core.domain.enums.InventoryItemUsageStatus;
import com.techchallenge.autorepair.core.domain.enums.QuoteStatus;
import com.techchallenge.autorepair.core.domain.enums.ServiceOrderAction;
import com.techchallenge.autorepair.core.domain.enums.ServiceOrderStatus;
import com.techchallenge.autorepair.core.domain.enums.UnitOfMeasure;
import com.techchallenge.autorepair.core.domain.events.DiagnosisFinished;
import com.techchallenge.autorepair.core.domain.events.InventoryItemReserved;
import com.techchallenge.autorepair.core.domain.events.QuoteGenerated;
import com.techchallenge.autorepair.core.domain.events.RequestedRepairJobAdded;
import com.techchallenge.autorepair.core.domain.events.ServiceOrderStatusChanged;
import com.techchallenge.autorepair.core.domain.events.UnrequestedRepairJobAdded;
import com.techchallenge.autorepair.core.domain.exceptions.DomainException;
import com.techchallenge.autorepair.core.domain.exceptions.InsufficientStockException;
import com.techchallenge.autorepair.core.domain.exceptions.InvalidServiceOrderTransitionException;
import com.techchallenge.autorepair.core.domain.exceptions.NotFoundException;
import com.techchallenge.autorepair.core.domain.results.FinishDiagnosisResult;
import com.techchallenge.autorepair.core.domain.valueobjects.Money;
import com.techchallenge.autorepair.core.domain.valueobjects.Quantity;
import com.techchallenge.autorepair.core.services.DomainEventService;
import com.techchallenge.autorepair.core.services.InventoryItemService;
import com.techchallenge.autorepair.core.services.RepairJobService;
import com.techchallenge.autorepair.core.services.ServiceOrderService;
import com.techchallenge.autorepair.core.services.TransactionService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class DiagnosisApplicationTest {

	private static final Instant NOW = Instant.parse("2026-12-19T13:00:00Z");
	private static final UUID CUSTOMER_ID = UUID.randomUUID();
	private static final UUID VEHICLE_ID = UUID.randomUUID();
	private static final UUID EMPLOYEE_ID = UUID.randomUUID();

	@Mock
	private ServiceOrderService serviceOrderService;

	@Mock
	private RepairJobService repairJobService;

	@Mock
	private InventoryItemService inventoryItemService;

	@Mock
	private TransactionService transactionService;

	@Mock
	private DomainEventService domainEventService;

	private DiagnosisApplication application;

	@BeforeEach
	void setUp() {
		application = new DiagnosisApplication(serviceOrderService, repairJobService, inventoryItemService,
				transactionService, domainEventService, Clock.fixed(NOW, ZoneOffset.UTC));
	}

	@Nested
	class AddRepairJob {

		private final RepairJob oilChange = new RepairJob(UUID.randomUUID(), "Troca de óleo", null,
				Money.of(new BigDecimal("120.00")), true, 3L);

		private void givenOrder(ServiceOrder order) {
			when(serviceOrderService.findServiceOrder(order.getId())).thenReturn(Optional.of(order));
		}

		private void givenRepairJob(RepairJob repairJob) {
			when(repairJobService.findRepairJob(repairJob.getId())).thenReturn(Optional.of(repairJob));
		}

		private void givenSaveReturnsTheOrder() {
			when(serviceOrderService.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
		}

		private AddRequestedRepairJobCommand requested(ServiceOrder order, UUID repairJobId, int quantity) {
			return new AddRequestedRepairJobCommand(order.getId(), repairJobId, quantity, EMPLOYEE_ID);
		}

		@Test
		void shouldStartTheDiagnosisWhenTheFirstRepairJobIsAddedToAReceivedOrder() {
			ServiceOrder received = ServiceOrderTestBuilder.inStatus(ServiceOrderStatus.RECEIVED).version(4L).build();
			givenOrder(received);
			givenRepairJob(oilChange);
			givenSaveReturnsTheOrder();

			ServiceOrder order = application.addRequestedRepairJob(requested(received, oilChange.getId(), 2));

			assertThat(order.getId()).isEqualTo(received.getId());
			assertThat(order.getStatus()).isEqualTo(ServiceOrderStatus.IN_DIAGNOSIS);
			assertThat(order.getMechanicId()).isEqualTo(EMPLOYEE_ID);
			assertThat(order.getDiagnosisStartedAt()).isEqualTo(NOW);
			assertThat(order.getVersion()).isEqualTo(4L);
			assertThat(order.getRequestedRepairJobs()).singleElement().satisfies(job -> {
				assertThat(job.getRepairJobId()).isEqualTo(oilChange.getId());
				assertThat(job.getName()).isEqualTo("Troca de óleo");
				assertThat(job.getUnitPrice()).isEqualTo(Money.of(new BigDecimal("120.00")));
				assertThat(job.getQuantity()).isEqualTo(2);
				assertThat(job.getAddedAt()).isEqualTo(NOW);
			});
			assertThat(order.getUnrequestedRepairJobs()).isEmpty();
			assertTransitionAdded(received, order, ServiceOrderStatus.IN_DIAGNOSIS, NOW, EMPLOYEE_ID);
			InOrder inOrder = inOrder(serviceOrderService, domainEventService);
			inOrder.verify(serviceOrderService).save(order);
			inOrder.verify(domainEventService).publish(any());
			assertThat(publishedEvents(domainEventService)).containsExactly(
					new RequestedRepairJobAdded(order.getId(), oilChange.getId(), 2, EMPLOYEE_ID, NOW),
					new ServiceOrderStatusChanged(order.getId(), ServiceOrderStatus.RECEIVED,
							ServiceOrderStatus.IN_DIAGNOSIS, EMPLOYEE_ID, NOW));
		}

		@Test
		void shouldStartTheDiagnosisWhenTheFirstItemIsAnUnrequestedRepairJob() {
			ServiceOrder received = ServiceOrderTestBuilder.inStatus(ServiceOrderStatus.RECEIVED).build();
			givenOrder(received);
			givenRepairJob(oilChange);
			givenSaveReturnsTheOrder();

			ServiceOrder order = application.addUnrequestedRepairJob(
					new AddUnrequestedRepairJobCommand(received.getId(), oilChange.getId(), 1, EMPLOYEE_ID));

			assertThat(order.getStatus()).isEqualTo(ServiceOrderStatus.IN_DIAGNOSIS);
			assertThat(order.getMechanicId()).isEqualTo(EMPLOYEE_ID);
			assertThat(order.getDiagnosisStartedAt()).isEqualTo(NOW);
			assertThat(order.getUnrequestedRepairJobs()).singleElement()
				.satisfies(job -> assertThat(job.getRepairJobId()).isEqualTo(oilChange.getId()));
			assertTransitionAdded(received, order, ServiceOrderStatus.IN_DIAGNOSIS, NOW, EMPLOYEE_ID);
		}

		@Test
		void shouldKeepTheMechanicAndTheDiagnosisStartWhenTheOrderIsAlreadyInDiagnosis() {
			ServiceOrder inDiagnosis = ServiceOrderTestBuilder.inStatus(ServiceOrderStatus.IN_DIAGNOSIS).build();
			givenOrder(inDiagnosis);
			givenRepairJob(oilChange);
			givenSaveReturnsTheOrder();

			ServiceOrder order = application.addUnrequestedRepairJob(
					new AddUnrequestedRepairJobCommand(inDiagnosis.getId(), oilChange.getId(), 1, EMPLOYEE_ID));

			assertThat(order.getStatus()).isEqualTo(ServiceOrderStatus.IN_DIAGNOSIS);
			assertThat(order.getMechanicId()).isEqualTo(inDiagnosis.getMechanicId());
			assertThat(order.getDiagnosisStartedAt()).isEqualTo(inDiagnosis.getDiagnosisStartedAt());
			assertThat(order.getRepairJobs()).hasSize(inDiagnosis.getRepairJobs().size() + 1);
			assertThat(order.getInventoryItems()).isEqualTo(inDiagnosis.getInventoryItems());
			assertThat(order.getUnrequestedRepairJobs())
				.anySatisfy(job -> assertThat(job.getRepairJobId()).isEqualTo(oilChange.getId()));
			assertThat(order.getRequestedRepairJobs()).isEqualTo(inDiagnosis.getRequestedRepairJobs());
			assertThat(order.getStatusHistory()).as("o status não mudou: nenhuma transição nova")
				.isEqualTo(inDiagnosis.getStatusHistory());
			assertThat(publishedEvents(domainEventService)).as("sem mudança de status, só o serviço adicionado")
				.containsExactly(new UnrequestedRepairJobAdded(order.getId(), oilChange.getId(), 1, EMPLOYEE_ID, NOW));
		}

		@Test
		void shouldNotAddRepairJobWhenTheOrderDoesNotExist() {
			UUID orderId = UUID.randomUUID();
			when(serviceOrderService.findServiceOrder(orderId)).thenReturn(Optional.empty());

			assertThatThrownBy(() -> application
				.addRequestedRepairJob(new AddRequestedRepairJobCommand(orderId, oilChange.getId(), 1, EMPLOYEE_ID)))
				.isInstanceOf(NotFoundException.class)
				.hasMessage("Ordem de serviço não encontrada.");
			verify(serviceOrderService, never()).save(any());
		}

		@ParameterizedTest
		@EnumSource(value = ServiceOrderStatus.class, names = { "RECEIVED", "IN_DIAGNOSIS" },
				mode = EnumSource.Mode.EXCLUDE)
		void shouldNotAddRepairJobAfterTheDiagnosisIsFinished(ServiceOrderStatus status) {
			ServiceOrder order = ServiceOrderTestBuilder.inStatus(status).build();
			givenOrder(order);

			assertInvalidTransition(() -> application.addRequestedRepairJob(requested(order, oilChange.getId(), 1)),
					status, ServiceOrderAction.ADD_REQUESTED_REPAIR_JOB,
					"Serviços e peças só podem ser adicionados até o fim do diagnóstico, que gera o orçamento.");
			verify(serviceOrderService, never()).save(any());
		}

		@ParameterizedTest
		@EnumSource(value = ServiceOrderStatus.class, names = { "RECEIVED", "IN_DIAGNOSIS" },
				mode = EnumSource.Mode.EXCLUDE)
		void shouldNotAddUnrequestedRepairJobAfterTheDiagnosisIsFinished(ServiceOrderStatus status) {
			ServiceOrder order = ServiceOrderTestBuilder.inStatus(status).build();
			givenOrder(order);

			assertInvalidTransition(
					() -> application.addUnrequestedRepairJob(
							new AddUnrequestedRepairJobCommand(order.getId(), oilChange.getId(), 1, EMPLOYEE_ID)),
					status, ServiceOrderAction.ADD_UNREQUESTED_REPAIR_JOB,
					"Serviços e peças só podem ser adicionados até o fim do diagnóstico, que gera o orçamento.");
			verify(serviceOrderService, never()).save(any());
		}

		@Test
		void shouldNotAddRepairJobThatIsNotInTheCatalog() {
			ServiceOrder order = ServiceOrderTestBuilder.inStatus(ServiceOrderStatus.RECEIVED).build();
			givenOrder(order);
			UUID unknown = UUID.randomUUID();
			when(repairJobService.findRepairJob(unknown)).thenReturn(Optional.empty());

			assertThatThrownBy(() -> application.addRequestedRepairJob(requested(order, unknown, 1)))
				.isInstanceOf(NotFoundException.class)
				.hasMessage("Serviço não encontrado.");
			verify(serviceOrderService, never()).save(any());
		}

		@Test
		void shouldNotAddAnInactiveRepairJob() {
			ServiceOrder order = ServiceOrderTestBuilder.inStatus(ServiceOrderStatus.RECEIVED).build();
			givenOrder(order);
			RepairJob inactive = new RepairJob(UUID.randomUUID(), "Lavagem", null, Money.of(BigDecimal.TEN), false,
					1L);
			givenRepairJob(inactive);

			assertThatThrownBy(() -> application.addRequestedRepairJob(requested(order, inactive.getId(), 1)))
				.isInstanceOf(DomainException.class)
				.hasMessage("O serviço está inativo e não pode ser adicionado a novas OS.");
			verify(serviceOrderService, never()).save(any());
		}

		@Test
		void shouldNotAddTheSameRepairJobTwiceEvenIfOnceRequestedAndOnceNot() {
			ServiceOrder order = ServiceOrderTestBuilder.inStatus(ServiceOrderStatus.IN_DIAGNOSIS).build();
			givenOrder(order);
			ServiceOrderRepairJob onOrder = order.getRequestedRepairJobs().getFirst();
			givenRepairJob(new RepairJob(onOrder.getRepairJobId(), onOrder.getName(), null, onOrder.getUnitPrice(),
					true, 1L));

			assertThatThrownBy(() -> application.addUnrequestedRepairJob(new AddUnrequestedRepairJobCommand(
					order.getId(), onOrder.getRepairJobId(), 1, EMPLOYEE_ID)))
				.isInstanceOf(DomainException.class)
				.hasMessage("O serviço já está na OS.");
			verify(serviceOrderService, never()).save(any());
		}

	}

	@Nested
	class AddInventoryItem {

		/** Óleo vendido por litro: 10 em mãos, 3 reservados para outras OS, 7 disponíveis. */
		private final InventoryItem oil = new InventoryItem(UUID.randomUUID(), "Óleo 5W30", null,
				InventoryItemType.SUPPLY, UnitOfMeasure.LITER, Money.of(new BigDecimal("45.50")), Quantity.of(10),
				Quantity.of(3), 6L);

		/** Filtro vendido por unidade, com 5 em mãos e nenhum reservado. */
		private final InventoryItem filter = new InventoryItem(UUID.randomUUID(), "Filtro de óleo", null,
				InventoryItemType.PART, UnitOfMeasure.UNIT, Money.of(new BigDecimal("30.00")), Quantity.of(5),
				Quantity.zero(), 2L);

		private void givenOrder(ServiceOrder order) {
			when(serviceOrderService.findServiceOrder(order.getId())).thenReturn(Optional.of(order));
		}

		private void givenInventoryItem(InventoryItem item) {
			when(inventoryItemService.findInventoryItem(item.getId())).thenReturn(Optional.of(item));
		}

		/** A transação roda o trabalho e as gravações devolvem o que receberam. */
		private void givenTheSavesSucceed() {
			when(transactionService.inTransaction(any()))
				.thenAnswer(invocation -> invocation.<Supplier<?>>getArgument(0).get());
			when(serviceOrderService.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
			when(inventoryItemService.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
		}

		private AddInventoryItemCommand reserve(ServiceOrder order, InventoryItem item, String quantity) {
			return new AddInventoryItemCommand(order.getId(), item.getId(), Quantity.of(new BigDecimal(quantity)),
					EMPLOYEE_ID);
		}

		private void verifyNothingWasSaved() {
			verify(transactionService, never()).inTransaction(any());
			verify(serviceOrderService, never()).save(any());
			verify(inventoryItemService, never()).save(any());
		}

		@Test
		void shouldReserveTheItemAndStartTheDiagnosisOnAReceivedOrder() {
			ServiceOrder received = ServiceOrderTestBuilder.inStatus(ServiceOrderStatus.RECEIVED).version(1L).build();
			givenOrder(received);
			givenInventoryItem(oil);
			givenTheSavesSucceed();

			ServiceOrder order = application.addInventoryItem(reserve(received, oil, "4.5"));

			assertThat(order.getStatus()).isEqualTo(ServiceOrderStatus.IN_DIAGNOSIS);
			assertThat(order.getMechanicId()).isEqualTo(EMPLOYEE_ID);
			assertThat(order.getDiagnosisStartedAt()).isEqualTo(NOW);
			assertThat(order.getInventoryItems()).singleElement().satisfies(line -> {
				assertThat(line.getInventoryItemId()).isEqualTo(oil.getId());
				assertThat(line.getName()).isEqualTo("Óleo 5W30");
				assertThat(line.getUnitPrice()).isEqualTo(oil.getUnitPrice());
				assertThat(line.getReservedQuantity()).isEqualTo(Quantity.of(new BigDecimal("4.5")));
				assertThat(line.getUsageStatus()).isEqualTo(InventoryItemUsageStatus.RESERVED);
				assertThat(line.getAddedAt()).isEqualTo(NOW);
			});
			ArgumentCaptor<InventoryItem> saved = ArgumentCaptor.forClass(InventoryItem.class);
			verify(inventoryItemService).save(saved.capture());
			assertThat(saved.getValue().getOnHandQuantity()).isEqualTo(Quantity.of(10));
			assertThat(saved.getValue().getReservedQuantity()).isEqualTo(Quantity.of(new BigDecimal("7.5")));
			assertThat(saved.getValue().getVersion()).isEqualTo(6L);
			assertTransitionAdded(received, order, ServiceOrderStatus.IN_DIAGNOSIS, NOW, EMPLOYEE_ID);
			assertThat(publishedEvents(domainEventService)).containsExactly(
					new InventoryItemReserved(order.getId(), oil.getId(), Quantity.of(new BigDecimal("4.5")),
							EMPLOYEE_ID, NOW),
					new ServiceOrderStatusChanged(order.getId(), ServiceOrderStatus.RECEIVED,
							ServiceOrderStatus.IN_DIAGNOSIS, EMPLOYEE_ID, NOW));
		}

		@Test
		void shouldSaveTheOrderAndTheReservationInTheSameTransaction() {
			ServiceOrder received = ServiceOrderTestBuilder.inStatus(ServiceOrderStatus.RECEIVED).build();
			givenOrder(received);
			givenInventoryItem(filter);
			when(transactionService.inTransaction(any())).thenReturn(received);

			application.addInventoryItem(reserve(received, filter, "1"));

			// Sem rodar o trabalho da transação, nada é gravado: as duas gravações estão dentro dela.
			verify(transactionService).inTransaction(any());
			verify(serviceOrderService, never()).save(any());
			verify(inventoryItemService, never()).save(any());
		}

		@Test
		void shouldAddTheQuantityToTheReservationWhenTheItemIsAlreadyOnTheOrder() {
			ServiceOrder inDiagnosis = ServiceOrderTestBuilder.inStatus(ServiceOrderStatus.IN_DIAGNOSIS).build();
			ServiceOrderInventoryItem onOrder = inDiagnosis.getInventoryItems().getFirst();
			InventoryItem sameItem = new InventoryItem(onOrder.getInventoryItemId(), "Óleo 5W30 (novo nome)", null,
					InventoryItemType.SUPPLY, UnitOfMeasure.LITER, Money.of(new BigDecimal("99.00")), Quantity.of(20),
					onOrder.getReservedQuantity(), 3L);
			givenOrder(inDiagnosis);
			givenInventoryItem(sameItem);
			givenTheSavesSucceed();

			ServiceOrder order = application.addInventoryItem(reserve(inDiagnosis, sameItem, "2"));

			assertThat(order.getMechanicId()).isEqualTo(inDiagnosis.getMechanicId());
			assertThat(order.getDiagnosisStartedAt()).isEqualTo(inDiagnosis.getDiagnosisStartedAt());
			assertThat(order.getInventoryItems()).singleElement().satisfies(line -> {
				assertThat(line.getId()).isEqualTo(onOrder.getId());
				assertThat(line.getReservedQuantity()).isEqualTo(onOrder.getReservedQuantity().plus(Quantity.of(2)));
				assertThat(line.getName()).isEqualTo(onOrder.getName());
				assertThat(line.getUnitPrice()).isEqualTo(onOrder.getUnitPrice());
				assertThat(line.getAddedAt()).isEqualTo(onOrder.getAddedAt());
			});
			assertThat(order.getRepairJobs()).isEqualTo(inDiagnosis.getRepairJobs());
			assertThat(order.getStatusHistory()).isEqualTo(inDiagnosis.getStatusHistory());
		}

		@Test
		void shouldAddANewLineAndKeepTheOtherItemsWhenTheItemIsNotYetOnTheOrder() {
			ServiceOrder inDiagnosis = ServiceOrderTestBuilder.inStatus(ServiceOrderStatus.IN_DIAGNOSIS).build();
			ServiceOrderInventoryItem otherItem = inDiagnosis.getInventoryItems().getFirst();
			givenOrder(inDiagnosis);
			givenInventoryItem(filter);
			givenTheSavesSucceed();

			ServiceOrder order = application.addInventoryItem(reserve(inDiagnosis, filter, "2"));

			assertThat(order.getInventoryItems()).hasSize(2).contains(otherItem);
			assertThat(order.getInventoryItems())
				.anySatisfy(line -> {
					assertThat(line.getInventoryItemId()).isEqualTo(filter.getId());
					assertThat(line.getReservedQuantity()).isEqualTo(Quantity.of(2));
				});
		}

		@Test
		void shouldReserveExactlyTheAvailableQuantity() {
			ServiceOrder received = ServiceOrderTestBuilder.inStatus(ServiceOrderStatus.RECEIVED).build();
			givenOrder(received);
			givenInventoryItem(oil);
			givenTheSavesSucceed();

			ServiceOrder order = application.addInventoryItem(reserve(received, oil, "7"));

			assertThat(order.getInventoryItems().getFirst().getReservedQuantity()).isEqualTo(Quantity.of(7));
		}

		@Test
		void shouldNotReserveMoreThanIsAvailable() {
			ServiceOrder received = ServiceOrderTestBuilder.inStatus(ServiceOrderStatus.RECEIVED).build();
			givenOrder(received);
			givenInventoryItem(oil);

			assertThatThrownBy(() -> application.addInventoryItem(reserve(received, oil, "7.001")))
				.isInstanceOfSatisfying(InsufficientStockException.class, ex -> {
					assertThat(ex.getInventoryItemId()).isEqualTo(oil.getId());
					assertThat(ex.getRequestedQuantity()).isEqualTo(Quantity.of(new BigDecimal("7.001")));
					assertThat(ex.getAvailableQuantity()).isEqualTo(Quantity.of(7));
				})
				.hasMessage("Estoque insuficiente de \"Óleo 5W30\": quantidade solicitada 7,001, disponível 7.");
			verifyNothingWasSaved();
			verifyNoInteractions(domainEventService);
		}

		@Test
		void shouldNotReserveAnItemWithoutStock() {
			assertNothingAvailable(Quantity.zero(), Quantity.zero());
		}

		@Test
		void shouldNotReserveAnItemFullyReservedForOtherOrders() {
			assertNothingAvailable(Quantity.of(5), Quantity.of(5));
		}

		/** Só o acréscimo conta: o que a OS já reservou não está mais no disponível. */
		@Test
		void shouldNotAddToTheReservationOfTheOrderMoreThanIsAvailable() {
			ServiceOrderInventoryItem line = ServiceOrderTestBuilder.reservedItem("Óleo 5W30", "45.50", "3");
			ServiceOrder inDiagnosis = ServiceOrderTestBuilder.inStatus(ServiceOrderStatus.IN_DIAGNOSIS)
				.inventoryItems(List.of(line))
				.build();
			InventoryItem stock = new InventoryItem(line.getInventoryItemId(), "Óleo 5W30", null,
					InventoryItemType.SUPPLY, UnitOfMeasure.LITER, line.getUnitPrice(), Quantity.of(5), Quantity.of(3),
					1L);
			givenOrder(inDiagnosis);
			givenInventoryItem(stock);

			assertThatThrownBy(() -> application.addInventoryItem(reserve(inDiagnosis, stock, "2.5")))
				.isInstanceOf(InsufficientStockException.class)
				.hasMessage("Estoque insuficiente de \"Óleo 5W30\": quantidade solicitada 2,5, disponível 2.");
			verifyNothingWasSaved();
			verifyNoInteractions(domainEventService);
		}

		private void assertNothingAvailable(Quantity onHand, Quantity reserved) {
			InventoryItem unavailable = new InventoryItem(UUID.randomUUID(), "Filtro de óleo", null,
					InventoryItemType.PART, UnitOfMeasure.UNIT, Money.of(new BigDecimal("30.00")), onHand, reserved, 2L);
			ServiceOrder received = ServiceOrderTestBuilder.inStatus(ServiceOrderStatus.RECEIVED).build();
			givenOrder(received);
			givenInventoryItem(unavailable);

			assertThatThrownBy(() -> application.addInventoryItem(reserve(received, unavailable, "1")))
				.isInstanceOf(InsufficientStockException.class)
				.hasMessage("Estoque insuficiente de \"Filtro de óleo\": quantidade solicitada 1, disponível 0.");
			verifyNothingWasSaved();
			verifyNoInteractions(domainEventService);
		}

		@Test
		void shouldNotReserveAFractionOfAnItemControlledByUnit() {
			ServiceOrder received = ServiceOrderTestBuilder.inStatus(ServiceOrderStatus.RECEIVED).build();
			givenOrder(received);
			givenInventoryItem(filter);

			assertThatThrownBy(() -> application.addInventoryItem(reserve(received, filter, "1.5")))
				.isInstanceOf(DomainException.class)
				.hasMessage(UnitOfMeasure.WHOLE_QUANTITIES_ONLY_MESSAGE);
			verifyNothingWasSaved();
		}

		@Test
		void shouldNotReserveAnItemThatIsNotInStock() {
			ServiceOrder received = ServiceOrderTestBuilder.inStatus(ServiceOrderStatus.RECEIVED).build();
			givenOrder(received);
			UUID unknown = UUID.randomUUID();
			when(inventoryItemService.findInventoryItem(unknown)).thenReturn(Optional.empty());

			assertThatThrownBy(() -> application.addInventoryItem(
					new AddInventoryItemCommand(received.getId(), unknown, Quantity.of(1), EMPLOYEE_ID)))
				.isInstanceOf(NotFoundException.class)
				.hasMessage("Peça/insumo não encontrada.");
			verifyNothingWasSaved();
		}

		@Test
		void shouldNotReserveForAnOrderThatDoesNotExist() {
			UUID orderId = UUID.randomUUID();
			when(serviceOrderService.findServiceOrder(orderId)).thenReturn(Optional.empty());

			assertThatThrownBy(() -> application
				.addInventoryItem(new AddInventoryItemCommand(orderId, oil.getId(), Quantity.of(1), EMPLOYEE_ID)))
				.isInstanceOf(NotFoundException.class)
				.hasMessage("Ordem de serviço não encontrada.");
			verifyNothingWasSaved();
		}

		@ParameterizedTest
		@EnumSource(value = ServiceOrderStatus.class, names = { "RECEIVED", "IN_DIAGNOSIS" },
				mode = EnumSource.Mode.EXCLUDE)
		void shouldNotReserveAfterTheDiagnosisIsFinished(ServiceOrderStatus status) {
			ServiceOrder order = ServiceOrderTestBuilder.inStatus(status).build();
			givenOrder(order);

			assertInvalidTransition(() -> application.addInventoryItem(reserve(order, oil, "1")), status,
					ServiceOrderAction.ADD_INVENTORY_ITEM,
					"Serviços e peças só podem ser adicionados até o fim do diagnóstico, que gera o orçamento.");
			verifyNothingWasSaved();
		}

	}

	@Nested
	class FinishDiagnosis {

		/** OS em diagnóstico; a gravação devolve a OS recebida. */
		private ServiceOrder givenOrderInDiagnosis(ServiceOrderTestBuilder builder) {
			ServiceOrder order = builder.customerId(CUSTOMER_ID).vehicleId(VEHICLE_ID).build();
			givenOrder(order);
			when(serviceOrderService.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
			return order;
		}

		private ServiceOrder givenOrderInDiagnosis() {
			return givenOrderInDiagnosis(ServiceOrderTestBuilder.inStatus(ServiceOrderStatus.IN_DIAGNOSIS));
		}

		private void givenOrder(ServiceOrder order) {
			when(serviceOrderService.findServiceOrder(order.getId())).thenReturn(Optional.of(order));
		}

		@Test
		void shouldAwaitApprovalWithAPendingQuoteOfTheServicesAndPartsOfTheOrder() {
			ServiceOrder inDiagnosis = givenOrderInDiagnosis(
					ServiceOrderTestBuilder.inStatus(ServiceOrderStatus.IN_DIAGNOSIS).version(7L));

			ServiceOrder order = application.finishDiagnosis(new FinishDiagnosisCommand(inDiagnosis.getId(), EMPLOYEE_ID))
				.serviceOrder();

			assertThat(order.getId()).isEqualTo(inDiagnosis.getId());
			assertThat(order.getStatus()).isEqualTo(ServiceOrderStatus.AWAITING_APPROVAL);
			assertThat(order.getDiagnosisFinishedAt()).isEqualTo(NOW);
			assertThat(order.getMechanicId()).isEqualTo(inDiagnosis.getMechanicId());
			assertThat(order.getDiagnosisStartedAt()).isEqualTo(inDiagnosis.getDiagnosisStartedAt());
			assertThat(order.getRepairJobs()).isEqualTo(inDiagnosis.getRepairJobs());
			assertThat(order.getInventoryItems()).isEqualTo(inDiagnosis.getInventoryItems());
			assertThat(order.getVersion()).isEqualTo(7L);
			assertThat(order.getQuote()).hasValueSatisfying(quote -> {
				// 120 × 1 + 80 × 2 serviços; 45,50 × 4,5 peças
				assertThat(quote.getServicesTotal()).isEqualTo(Money.of(new BigDecimal("280")));
				assertThat(quote.getPartsTotal()).isEqualTo(Money.of(new BigDecimal("204.75")));
				assertThat(quote.getTotalAmount()).isEqualTo(Money.of(new BigDecimal("484.75")));
				assertThat(quote.getStatus()).isEqualTo(QuoteStatus.PENDING);
				assertThat(quote.getGeneratedAt()).isEqualTo(NOW);
			});
			assertTransitionAdded(inDiagnosis, order, ServiceOrderStatus.AWAITING_APPROVAL, NOW, EMPLOYEE_ID);
			verify(serviceOrderService).save(order);
			verifyNoInteractions(transactionService, inventoryItemService, repairJobService);
		}

		@Test
		void shouldQuoteThePricesFrozenWhenTheItemsWereAdded() {
			ServiceOrderRepairJob brakes = ServiceOrderTestBuilder.repairJob(true, "Freios", "99.90", 1);
			ServiceOrder inDiagnosis = givenOrderInDiagnosis(ServiceOrderTestBuilder
				.inStatus(ServiceOrderStatus.IN_DIAGNOSIS)
				.repairJobs(List.of(brakes))
				.inventoryItems(List.of()));

			ServiceOrder order = application.finishDiagnosis(new FinishDiagnosisCommand(inDiagnosis.getId(), EMPLOYEE_ID))
				.serviceOrder();

			assertThat(order.getQuote()).hasValueSatisfying(quote -> {
				assertThat(quote.getServicesTotal()).isEqualTo(Money.of(new BigDecimal("99.90")));
				assertThat(quote.getPartsTotal()).isEqualTo(Money.zero(Money.DEFAULT_CURRENCY));
			});
		}

		@Test
		void shouldPublishThatTheDiagnosisFinishedAndTheQuoteWasGeneratedOnlyAfterTheOrderIsSaved() {
			ServiceOrder inDiagnosis = givenOrderInDiagnosis();
			when(domainEventService.publish(any())).thenReturn(true);

			FinishDiagnosisResult result = application.finishDiagnosis(new FinishDiagnosisCommand(inDiagnosis.getId(), EMPLOYEE_ID));

			assertThat(result.quoteSentToCustomer()).isTrue();
			InOrder inOrder = inOrder(serviceOrderService, domainEventService);
			inOrder.verify(serviceOrderService).save(result.serviceOrder());
			inOrder.verify(domainEventService).publish(any());
			UUID id = inDiagnosis.getId();
			assertThat(publishedEvents(domainEventService)).containsExactly(new DiagnosisFinished(id, EMPLOYEE_ID, NOW),
					new ServiceOrderStatusChanged(id, ServiceOrderStatus.IN_DIAGNOSIS,
							ServiceOrderStatus.AWAITING_APPROVAL, EMPLOYEE_ID, NOW),
					new QuoteGenerated(id, result.serviceOrder().getQuote().orElseThrow().getTotalAmount(), NOW));
		}

		@Test
		void shouldKeepTheDiagnosisFinishedWhenTheQuoteCannotBeSent() {
			ServiceOrder inDiagnosis = givenOrderInDiagnosis();
			when(domainEventService.publish(any())).thenReturn(false);

			FinishDiagnosisResult result = application.finishDiagnosis(new FinishDiagnosisCommand(inDiagnosis.getId(), EMPLOYEE_ID));

			assertThat(result.quoteSentToCustomer()).isFalse();
			assertThat(result.serviceOrder().getStatus()).isEqualTo(ServiceOrderStatus.AWAITING_APPROVAL);
			verify(serviceOrderService).save(result.serviceOrder());
		}

		@Test
		void shouldNotFinishDiagnosisWhenTheOrderDoesNotExist() {
			UUID orderId = UUID.randomUUID();
			when(serviceOrderService.findServiceOrder(orderId)).thenReturn(Optional.empty());

			assertThatThrownBy(() -> application.finishDiagnosis(new FinishDiagnosisCommand(orderId, EMPLOYEE_ID)))
				.isInstanceOf(NotFoundException.class)
				.hasMessage("Ordem de serviço não encontrada.");
			verify(serviceOrderService, never()).save(any());
			verifyNoInteractions(domainEventService);
		}

		@Test
		void shouldNotFinishDiagnosisWhenTheOrderIsStillReceived() {
			ServiceOrder received = ServiceOrderTestBuilder.inStatus(ServiceOrderStatus.RECEIVED).build();
			givenOrder(received);

			assertThatThrownBy(() -> application.finishDiagnosis(new FinishDiagnosisCommand(received.getId(), EMPLOYEE_ID)))
				.isInstanceOf(InvalidServiceOrderTransitionException.class)
				.hasMessage("Não é possível finalizar o diagnóstico: a OS está com status \"Recebida\". "
						+ "O diagnóstico ainda não foi iniciado: adicione um serviço ou uma peça antes.");
			verify(serviceOrderService, never()).save(any());
		}

		@ParameterizedTest
		@EnumSource(value = ServiceOrderStatus.class, names = { "RECEIVED", "IN_DIAGNOSIS" },
				mode = EnumSource.Mode.EXCLUDE)
		void shouldNotFinishDiagnosisTwice(ServiceOrderStatus status) {
			ServiceOrder order = ServiceOrderTestBuilder.inStatus(status).build();
			givenOrder(order);

			assertInvalidTransition(() -> application.finishDiagnosis(new FinishDiagnosisCommand(order.getId(), EMPLOYEE_ID)),
					status, ServiceOrderAction.FINISH_DIAGNOSIS, "O diagnóstico já foi finalizado.");
			verify(serviceOrderService, never()).save(any());
		}

	}

}
