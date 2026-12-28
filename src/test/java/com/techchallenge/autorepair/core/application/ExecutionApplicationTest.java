package com.techchallenge.autorepair.core.application;

import static com.techchallenge.autorepair.core.application.ServiceOrderCommandAssertions.assertInvalidTransition;
import static com.techchallenge.autorepair.core.application.ServiceOrderCommandAssertions.assertTransitionAdded;
import static com.techchallenge.autorepair.core.application.ServiceOrderCommandAssertions.publishedEvents;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;
import java.util.stream.Stream;

import com.techchallenge.autorepair.core.domain.commands.serviceorder.CalculateAverageExecutionTimeCommand;
import com.techchallenge.autorepair.core.domain.commands.serviceorder.FinishExecutionCommand;
import com.techchallenge.autorepair.core.domain.commands.serviceorder.ReleaseInventoryItemReservationCommand;
import com.techchallenge.autorepair.core.domain.commands.serviceorder.StartExecutionCommand;
import com.techchallenge.autorepair.core.domain.commands.serviceorder.UseInventoryItemCommand;
import com.techchallenge.autorepair.core.domain.entities.InventoryItem;
import com.techchallenge.autorepair.core.domain.entities.ServiceOrder;
import com.techchallenge.autorepair.core.domain.entities.ServiceOrderInventoryItem;
import com.techchallenge.autorepair.core.domain.entities.ServiceOrderTestBuilder;
import com.techchallenge.autorepair.core.domain.enums.InventoryItemType;
import com.techchallenge.autorepair.core.domain.enums.InventoryItemUsageStatus;
import com.techchallenge.autorepair.core.domain.enums.QuoteStatus;
import com.techchallenge.autorepair.core.domain.enums.ServiceOrderAction;
import com.techchallenge.autorepair.core.domain.enums.ServiceOrderStatus;
import com.techchallenge.autorepair.core.domain.enums.UnitOfMeasure;
import com.techchallenge.autorepair.core.domain.events.ExecutionFinished;
import com.techchallenge.autorepair.core.domain.events.ExecutionStarted;
import com.techchallenge.autorepair.core.domain.events.InventoryItemReservationReleased;
import com.techchallenge.autorepair.core.domain.events.InventoryItemStockDeducted;
import com.techchallenge.autorepair.core.domain.events.InventoryItemUsed;
import com.techchallenge.autorepair.core.domain.events.ServiceOrderStatusChanged;
import com.techchallenge.autorepair.core.domain.exceptions.DomainException;
import com.techchallenge.autorepair.core.domain.exceptions.InvalidServiceOrderTransitionException;
import com.techchallenge.autorepair.core.domain.exceptions.NotFoundException;
import com.techchallenge.autorepair.core.domain.results.AverageExecutionTimeResult;
import com.techchallenge.autorepair.core.domain.results.FinishExecutionResult;
import com.techchallenge.autorepair.core.domain.valueobjects.Period;
import com.techchallenge.autorepair.core.domain.valueobjects.Quantity;
import com.techchallenge.autorepair.core.services.DomainEventService;
import com.techchallenge.autorepair.core.services.InventoryItemService;
import com.techchallenge.autorepair.core.services.ServiceOrderService;
import com.techchallenge.autorepair.core.services.TransactionService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class ExecutionApplicationTest {

	private static final UUID CUSTOMER_ID = UUID.randomUUID();
	private static final UUID VEHICLE_ID = UUID.randomUUID();
	private static final UUID EMPLOYEE_ID = UUID.randomUUID();
	/** Depois de todos os marcos do {@link ServiceOrderTestBuilder}, para a execução e a entrega. */
	private static final Instant LATER = ServiceOrderTestBuilder.at(10);

	@Mock
	private ServiceOrderService serviceOrderService;

	@Mock
	private InventoryItemService inventoryItemService;

	@Mock
	private TransactionService transactionService;

	@Mock
	private DomainEventService domainEventService;

	private ExecutionApplication application;

	@BeforeEach
	void setUp() {
		application = new ExecutionApplication(serviceOrderService, inventoryItemService, transactionService,
				domainEventService, Clock.fixed(LATER, ZoneOffset.UTC));
	}

	private void givenTheOrder(ServiceOrder order) {
		when(serviceOrderService.findServiceOrder(order.getId())).thenReturn(Optional.of(order));
	}

	@Nested
	class StartExecution {

		@Test
		void shouldStartTheExecutionOfAnApprovedOrderKeepingTheReservations() {
			ServiceOrder approved = ServiceOrderTestBuilder.inStatus(ServiceOrderStatus.AWAITING_APPROVAL)
				.quoteStatus(QuoteStatus.APPROVED)
				.version(5L)
				.build();
			givenTheOrder(approved);
			when(serviceOrderService.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

			ServiceOrder order = application.startExecution(new StartExecutionCommand(approved.getId(), EMPLOYEE_ID));

			assertThat(order.getStatus()).isEqualTo(ServiceOrderStatus.IN_PROGRESS);
			assertThat(order.getExecutionStartedAt()).isEqualTo(LATER);
			assertThat(order.getExecutionFinishedAt()).isNull();
			assertThat(order.getMechanicId()).isEqualTo(approved.getMechanicId());
			assertThat(order.getQuote()).isEqualTo(approved.getQuote());
			assertThat(order.getInventoryItems()).isEqualTo(approved.getInventoryItems())
				.allMatch(ServiceOrderInventoryItem::isReserved);
			assertTransitionAdded(approved, order, ServiceOrderStatus.IN_PROGRESS, LATER, EMPLOYEE_ID);
			assertThat(order.getVersion()).isEqualTo(5L);
			InOrder inOrder = inOrder(serviceOrderService, domainEventService);
			inOrder.verify(serviceOrderService).save(order);
			inOrder.verify(domainEventService).publish(any());
			verifyNoInteractions(transactionService, inventoryItemService);
			assertThat(publishedEvents(domainEventService))
				.containsExactly(new ExecutionStarted(order.getId(), EMPLOYEE_ID, LATER),
					new ServiceOrderStatusChanged(order.getId(), ServiceOrderStatus.AWAITING_APPROVAL,
							ServiceOrderStatus.IN_PROGRESS, EMPLOYEE_ID, LATER));
		}

		@Test
		void shouldNotStartTheExecutionBeforeTheCustomerApprovesTheQuote() {
			ServiceOrder pending = ServiceOrderTestBuilder.inStatus(ServiceOrderStatus.AWAITING_APPROVAL).build();
			givenTheOrder(pending);

			assertThatThrownBy(() -> application.startExecution(new StartExecutionCommand(pending.getId(), EMPLOYEE_ID)))
				.isInstanceOf(InvalidServiceOrderTransitionException.class)
				.hasMessage("Não é possível iniciar a execução: a OS está com status \"Aguardando aprovação\". "
						+ "O orçamento ainda não foi aprovado pelo cliente.");
			verify(serviceOrderService, never()).save(any());
		}

		@ParameterizedTest
		@EnumSource(value = ServiceOrderStatus.class, names = { "RECEIVED", "IN_DIAGNOSIS" })
		void shouldNotStartTheExecutionBeforeTheDiagnosisIsFinished(ServiceOrderStatus status) {
			ServiceOrder order = ServiceOrderTestBuilder.inStatus(status).build();
			givenTheOrder(order);

			assertInvalidTransition(() -> application.startExecution(new StartExecutionCommand(order.getId(), EMPLOYEE_ID)),
					status, ServiceOrderAction.START_EXECUTION, "O diagnóstico ainda não foi finalizado.");
			verify(serviceOrderService, never()).save(any());
		}

		@Test
		void shouldNotStartTheExecutionTwice() {
			ServiceOrder inProgress = ServiceOrderTestBuilder.inStatus(ServiceOrderStatus.IN_PROGRESS).build();
			givenTheOrder(inProgress);

			assertInvalidTransition(() -> application.startExecution(new StartExecutionCommand(inProgress.getId(), EMPLOYEE_ID)),
					ServiceOrderStatus.IN_PROGRESS, ServiceOrderAction.START_EXECUTION, "A execução já foi iniciada.");
			verify(serviceOrderService, never()).save(any());
		}

		@ParameterizedTest
		@CsvSource({ "FINISHED, APPROVED", "FINISHED, REJECTED", "DELIVERED, APPROVED", "DELIVERED, REJECTED" })
		void shouldNotStartTheExecutionOfAFinishedOrder(ServiceOrderStatus status, QuoteStatus decision) {
			ServiceOrder order = ServiceOrderTestBuilder.inStatus(status, decision).build();
			givenTheOrder(order);

			assertInvalidTransition(() -> application.startExecution(new StartExecutionCommand(order.getId(), EMPLOYEE_ID)),
					status, ServiceOrderAction.START_EXECUTION, "A OS já foi finalizada.");
			verify(serviceOrderService, never()).save(any());
		}

		@Test
		void shouldNotStartTheExecutionOfAnUnknownOrder() {
			UUID unknown = UUID.randomUUID();
			when(serviceOrderService.findServiceOrder(unknown)).thenReturn(Optional.empty());

			assertThatThrownBy(() -> application.startExecution(new StartExecutionCommand(unknown, EMPLOYEE_ID)))
				.isInstanceOf(NotFoundException.class)
				.hasMessage("Ordem de serviço não encontrada.");
		}

	}

	/**
	 * "Utiliza peça/insumo na OS" e "Não utiliza peça/insumo na OS" (fluxo 3.1, ADR-0009). A
	 * OS em execução tem 4,5 litros de óleo e 2 filtros reservados.
	 */
	@Nested
	class ResolveInventoryItem {

		private final ServiceOrderInventoryItem oil = ServiceOrderTestBuilder.reservedItem("Óleo 5W30", "45.50", "4.5");
		private final ServiceOrderInventoryItem filter = ServiceOrderTestBuilder.reservedItem("Filtro de óleo", "30",
				"2");

		private ServiceOrder givenAnOrderInProgress(ServiceOrderInventoryItem... items) {
			ServiceOrder order = ServiceOrderTestBuilder.inStatus(ServiceOrderStatus.IN_PROGRESS)
				.inventoryItems(List.of(items))
				.version(6L)
				.build();
			givenTheOrder(order);
			return order;
		}

		/** O estoque da linha: 10 em mãos, 6 reservados (contando os desta OS). */
		private void givenTheStockOf(ServiceOrderInventoryItem line, UnitOfMeasure unit) {
			when(inventoryItemService.findInventoryItem(line.getInventoryItemId()))
				.thenReturn(Optional.of(new InventoryItem(line.getInventoryItemId(), line.getName(), null,
						InventoryItemType.PART, unit, line.getUnitPrice(), Quantity.of(10), Quantity.of(6), 3L)));
		}

		private void givenTheSavesSucceed() {
			when(transactionService.inTransaction(any()))
				.thenAnswer(invocation -> invocation.<Supplier<?>>getArgument(0).get());
			when(serviceOrderService.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
			when(inventoryItemService.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
		}

		private UseInventoryItemCommand use(ServiceOrder order, ServiceOrderInventoryItem line, String quantity) {
			return new UseInventoryItemCommand(order.getId(), line.getInventoryItemId(),
					Quantity.of(new BigDecimal(quantity)), EMPLOYEE_ID);
		}

		private ReleaseInventoryItemReservationCommand release(ServiceOrder order, ServiceOrderInventoryItem line) {
			return new ReleaseInventoryItemReservationCommand(order.getId(), line.getInventoryItemId(), EMPLOYEE_ID);
		}

		private void assertSavedStock(String onHand, String reserved) {
			ArgumentCaptor<InventoryItem> saved = ArgumentCaptor.forClass(InventoryItem.class);
			verify(inventoryItemService).save(saved.capture());
			assertThat(saved.getValue().getOnHandQuantity()).isEqualTo(Quantity.of(new BigDecimal(onHand)));
			assertThat(saved.getValue().getReservedQuantity()).isEqualTo(Quantity.of(new BigDecimal(reserved)));
			assertThat(saved.getValue().getVersion()).isEqualTo(3L);
		}

		private void verifyNothingWasSaved() {
			verify(serviceOrderService, never()).save(any());
			verify(inventoryItemService, never()).save(any());
			verifyNoInteractions(transactionService, domainEventService);
		}

		@Test
		void shouldDeductTheUsedQuantityFromTheStockAndConsumeTheReservation() {
			ServiceOrder inProgress = givenAnOrderInProgress(oil, filter);
			givenTheStockOf(oil, UnitOfMeasure.LITER);
			givenTheSavesSucceed();

			ServiceOrder order = application.useInventoryItem(use(inProgress, oil, "4.5"));

			assertThat(order.getInventoryItems()).hasSize(2);
			assertThat(order.getInventoryItems().getFirst()).satisfies(used -> {
				assertThat(used.getId()).isEqualTo(oil.getId());
				assertThat(used.getUsageStatus()).isEqualTo(InventoryItemUsageStatus.USED);
				assertThat(used.getUsedQuantity()).isEqualTo(oil.getReservedQuantity());
				assertThat(used.getReservedQuantity()).isEqualTo(oil.getReservedQuantity());
				assertThat(used.getResolvedAt()).isEqualTo(LATER);
			});
			assertThat(order.getInventoryItems().getLast()).isSameAs(filter);
			assertSavedStock("5.5", "1.5");
		}

		@Test
		void shouldReleaseTheLeftoverWhenLessThanTheReservedQuantityIsUsed() {
			ServiceOrder inProgress = givenAnOrderInProgress(oil);
			givenTheStockOf(oil, UnitOfMeasure.LITER);
			givenTheSavesSucceed();

			ServiceOrder order = application.useInventoryItem(use(inProgress, oil, "3"));

			assertThat(order.getInventoryItems()).singleElement().satisfies(used -> {
				assertThat(used.getUsageStatus()).isEqualTo(InventoryItemUsageStatus.USED);
				assertThat(used.getUsedQuantity()).isEqualTo(Quantity.of(3));
				assertThat(used.getReservedQuantity()).isEqualTo(oil.getReservedQuantity());
			});
			// Só o usado sai do estoque em mãos, mas a reserva inteira é encerrada
			assertSavedStock("7", "1.5");
			UUID oilId = oil.getInventoryItemId();
			assertThat(publishedEvents(domainEventService)).containsExactly(
					new InventoryItemUsed(order.getId(), oilId, Quantity.of(3), EMPLOYEE_ID, LATER),
					new InventoryItemStockDeducted(oilId, order.getId(), Quantity.of(3), LATER),
					new InventoryItemReservationReleased(order.getId(), oilId, Quantity.of(new BigDecimal("1.5")),
							LATER));
		}

		@Test
		void shouldPublishTheUsageAndTheDeductionOnlyAfterSavingBothInTheSameTransaction() {
			ServiceOrder inProgress = givenAnOrderInProgress(oil);
			givenTheStockOf(oil, UnitOfMeasure.LITER);
			givenTheSavesSucceed();

			ServiceOrder order = application.useInventoryItem(use(inProgress, oil, "4.5"));

			InOrder inOrder = inOrder(transactionService, inventoryItemService, serviceOrderService,
					domainEventService);
			inOrder.verify(transactionService).inTransaction(any());
			inOrder.verify(inventoryItemService).save(any());
			inOrder.verify(serviceOrderService).save(order);
			inOrder.verify(domainEventService).publish(any());
			assertThat(publishedEvents(domainEventService)).containsExactly(
					new InventoryItemUsed(order.getId(), oil.getInventoryItemId(), oil.getReservedQuantity(),
							EMPLOYEE_ID, LATER),
					new InventoryItemStockDeducted(oil.getInventoryItemId(), order.getId(), oil.getReservedQuantity(),
							LATER));
		}

		@Test
		void shouldReturnTheReservationToTheStockWhenTheItemIsNotUsed() {
			ServiceOrder inProgress = givenAnOrderInProgress(oil, filter);
			givenTheStockOf(oil, UnitOfMeasure.LITER);
			givenTheSavesSucceed();

			ServiceOrder order = application.releaseInventoryItemReservation(release(inProgress, oil));

			assertThat(order.getInventoryItems().getFirst()).satisfies(released -> {
				assertThat(released.getId()).isEqualTo(oil.getId());
				assertThat(released.getUsageStatus()).isEqualTo(InventoryItemUsageStatus.RELEASED);
				assertThat(released.getUsedQuantity()).isNull();
				assertThat(released.getResolvedAt()).isEqualTo(LATER);
			});
			assertThat(order.getInventoryItems().getLast()).isSameAs(filter);
			assertSavedStock("10", "1.5");
			verify(transactionService).inTransaction(any());
			assertThat(publishedEvents(domainEventService))
				.containsExactly(new InventoryItemReservationReleased(order.getId(),
					oil.getInventoryItemId(), oil.getReservedQuantity(), LATER));
		}

		@Test
		void shouldKeepTheStatusTheQuoteAndTheHistoryOfTheOrder() {
			ServiceOrder inProgress = givenAnOrderInProgress(oil);
			givenTheStockOf(oil, UnitOfMeasure.LITER);
			givenTheSavesSucceed();

			ServiceOrder used = application.useInventoryItem(use(inProgress, oil, "1"));
			ServiceOrder released = application.releaseInventoryItemReservation(release(inProgress, oil));

			assertThat(List.of(used, released)).allSatisfy(order -> {
				assertThat(order.getStatus()).isEqualTo(ServiceOrderStatus.IN_PROGRESS);
				assertThat(order.getQuote()).containsSame(inProgress.getQuote().orElseThrow());
				assertThat(order.getStatusHistory()).isEqualTo(inProgress.getStatusHistory());
				assertThat(order.getMechanicId()).isEqualTo(inProgress.getMechanicId());
				assertThat(order.getExecutionStartedAt()).isEqualTo(inProgress.getExecutionStartedAt());
				assertThat(order.getExecutionFinishedAt()).isNull();
				assertThat(order.getVersion()).isEqualTo(6L);
			});
		}

		@Test
		void shouldNotUseMoreThanTheReservedQuantity() {
			ServiceOrder inProgress = givenAnOrderInProgress(oil);
			givenTheStockOf(oil, UnitOfMeasure.LITER);

			assertThatThrownBy(() -> application.useInventoryItem(use(inProgress, oil, "4.501")))
				.isInstanceOf(DomainException.class)
				.hasMessage("A quantidade usada não pode ser maior que a quantidade reservada para a OS.");
			verifyNothingWasSaved();
		}

		@Test
		void shouldNotUseAFractionOfAnItemControlledByUnit() {
			ServiceOrder inProgress = givenAnOrderInProgress(filter);
			givenTheStockOf(filter, UnitOfMeasure.UNIT);

			assertThatThrownBy(() -> application.useInventoryItem(use(inProgress, filter, "1.5")))
				.isInstanceOf(DomainException.class)
				.hasMessage(UnitOfMeasure.WHOLE_QUANTITIES_ONLY_MESSAGE);
			verifyNothingWasSaved();
		}

		@Test
		void shouldNotResolveAnItemThatWasAlreadyUsed() {
			ServiceOrder inProgress = givenAnOrderInProgress(ServiceOrderTestBuilder.usedItem(oil));

			assertThatThrownBy(() -> application.useInventoryItem(use(inProgress, oil, "1")))
				.isInstanceOf(DomainException.class)
				.hasMessage("A peça/insumo já foi utilizada nesta OS.");
			assertThatThrownBy(() -> application.releaseInventoryItemReservation(release(inProgress, oil)))
				.isInstanceOf(DomainException.class)
				.hasMessage("A peça/insumo já foi utilizada nesta OS.");
			verifyNothingWasSaved();
		}

		@Test
		void shouldNotResolveAnItemWhoseReservationWasAlreadyReleased() {
			ServiceOrder inProgress = givenAnOrderInProgress(ServiceOrderTestBuilder.releasedItem(oil));

			assertThatThrownBy(() -> application.useInventoryItem(use(inProgress, oil, "1")))
				.isInstanceOf(DomainException.class)
				.hasMessage("A reserva da peça/insumo já foi liberada nesta OS.");
			assertThatThrownBy(() -> application.releaseInventoryItemReservation(release(inProgress, oil)))
				.isInstanceOf(DomainException.class)
				.hasMessage("A reserva da peça/insumo já foi liberada nesta OS.");
			verifyNothingWasSaved();
		}

		@Test
		void shouldNotResolveAnItemThatIsNotOnTheOrder() {
			ServiceOrder inProgress = givenAnOrderInProgress(oil);

			assertThatThrownBy(() -> application.useInventoryItem(use(inProgress, filter, "1")))
				.isInstanceOf(NotFoundException.class)
				.hasMessage("A peça/insumo não está nesta OS.");
			assertThatThrownBy(() -> application.releaseInventoryItemReservation(release(inProgress, filter)))
				.isInstanceOf(NotFoundException.class)
				.hasMessage("A peça/insumo não está nesta OS.");
			verifyNothingWasSaved();
		}

		@Test
		void shouldNotResolveAnItemThatIsMissingFromTheStock() {
			ServiceOrder inProgress = givenAnOrderInProgress(oil);
			when(inventoryItemService.findInventoryItem(oil.getInventoryItemId())).thenReturn(Optional.empty());

			assertThatThrownBy(() -> application.useInventoryItem(use(inProgress, oil, "1")))
				.isInstanceOf(NotFoundException.class)
				.hasMessage("Peça/insumo não encontrada.");
			assertThatThrownBy(() -> application.releaseInventoryItemReservation(release(inProgress, oil)))
				.isInstanceOf(NotFoundException.class)
				.hasMessage("Peça/insumo não encontrada.");
			verifyNothingWasSaved();
		}

		@Test
		void shouldNotResolveAnItemOfAnUnknownOrder() {
			ServiceOrder unknown = ServiceOrderTestBuilder.inStatus(ServiceOrderStatus.IN_PROGRESS).build();
			when(serviceOrderService.findServiceOrder(unknown.getId())).thenReturn(Optional.empty());

			assertThatThrownBy(() -> application.useInventoryItem(use(unknown, oil, "1")))
				.isInstanceOf(NotFoundException.class)
				.hasMessage("Ordem de serviço não encontrada.");
			assertThatThrownBy(() -> application.releaseInventoryItemReservation(release(unknown, oil)))
				.isInstanceOf(NotFoundException.class)
				.hasMessage("Ordem de serviço não encontrada.");
			verifyNothingWasSaved();
		}

		@ParameterizedTest
		@CsvSource({ "AWAITING_APPROVAL, A execução ainda não foi iniciada.", "FINISHED, A OS já foi finalizada." })
		void shouldNotResolveAnItemOutsideTheExecution(ServiceOrderStatus status, String hint) {
			ServiceOrder order = ServiceOrderTestBuilder.inStatus(status).build();
			ServiceOrderInventoryItem line = order.getInventoryItems().getFirst();
			givenTheOrder(order);

			assertInvalidTransition(() -> application.useInventoryItem(use(order, line, "1")), status,
					ServiceOrderAction.USE_INVENTORY_ITEM, hint);
			assertInvalidTransition(() -> application.releaseInventoryItemReservation(release(order, line)), status,
					ServiceOrderAction.RELEASE_INVENTORY_ITEM_RESERVATION, hint);
			verifyNothingWasSaved();
		}

	}

	@Nested
	class FinishExecution {

		/** OS em execução, com uma peça ainda reservada. */
		private ServiceOrder givenAnOrderInProgress(ServiceOrderTestBuilder builder) {
			ServiceOrder order = builder.customerId(CUSTOMER_ID).vehicleId(VEHICLE_ID).version(6L).build();
			givenTheOrder(order);
			return order;
		}

		private void givenTheSavesSucceed() {
			when(transactionService.inTransaction(any()))
				.thenAnswer(invocation -> invocation.<Supplier<?>>getArgument(0).get());
			when(serviceOrderService.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
			lenient().when(inventoryItemService.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
		}

		/** A peça/insumo do estoque da linha: 10 em mãos, 6 reservados (4,5 desta OS). */
		private InventoryItem givenTheStockOf(ServiceOrderInventoryItem line) {
			InventoryItem stock = new InventoryItem(line.getInventoryItemId(), line.getName(), null,
					InventoryItemType.SUPPLY, UnitOfMeasure.LITER, line.getUnitPrice(), Quantity.of(10), Quantity.of(6),
					3L);
			when(inventoryItemService.findInventoryItem(stock.getId())).thenReturn(Optional.of(stock));
			return stock;
		}

		@Test
		void shouldFinishTheOrderAndReleaseThePartsThatWereNotUsed() {
			ServiceOrder inProgress = givenAnOrderInProgress(
					ServiceOrderTestBuilder.inStatus(ServiceOrderStatus.IN_PROGRESS));
			ServiceOrderInventoryItem line = inProgress.getInventoryItems().getFirst();
			givenTheStockOf(line);
			givenTheSavesSucceed();
			when(domainEventService.publish(any())).thenReturn(true);

			FinishExecutionResult result = application
				.finishExecution(new FinishExecutionCommand(inProgress.getId(), EMPLOYEE_ID));

			ServiceOrder order = result.serviceOrder();
			assertThat(order.getStatus()).isEqualTo(ServiceOrderStatus.FINISHED);
			assertThat(order.getExecutionStartedAt()).isEqualTo(inProgress.getExecutionStartedAt());
			assertThat(order.getExecutionFinishedAt()).isEqualTo(LATER);
			assertThat(order.getFinishedAt()).isEqualTo(LATER);
			assertThat(order.getDeliveredAt()).isNull();
			assertThat(order.getQuote()).isEqualTo(inProgress.getQuote());
			assertTransitionAdded(inProgress, order, ServiceOrderStatus.FINISHED, LATER, EMPLOYEE_ID);
			assertThat(order.getVersion()).isEqualTo(6L);
			assertThat(order.getInventoryItems()).singleElement().satisfies(released -> {
				assertThat(released.getId()).isEqualTo(line.getId());
				assertThat(released.getUsageStatus()).isEqualTo(InventoryItemUsageStatus.RELEASED);
				assertThat(released.getUsedQuantity()).isNull();
				assertThat(released.getResolvedAt()).isEqualTo(LATER);
			});
			ArgumentCaptor<InventoryItem> savedStock = ArgumentCaptor.forClass(InventoryItem.class);
			verify(inventoryItemService).save(savedStock.capture());
			// 6 reservados − 4,5 desta OS; os 10 em mãos não mudam (ADR-0028)
			assertThat(savedStock.getValue().getReservedQuantity()).isEqualTo(Quantity.of(new BigDecimal("1.5")));
			assertThat(savedStock.getValue().getOnHandQuantity()).isEqualTo(Quantity.of(10));
			assertThat(result.customerNotified()).isTrue();
		}

		@Test
		void shouldSaveTheStockAlwaysInTheSameOrder() {
			List<ServiceOrderInventoryItem> lines = Stream
				.of(ServiceOrderTestBuilder.reservedItem("Óleo", "40", "2"),
						ServiceOrderTestBuilder.reservedItem("Filtro", "30", "1"))
				.sorted(Comparator.comparing(ServiceOrderInventoryItem::getInventoryItemId).reversed())
				.toList();
			ServiceOrder inProgress = givenAnOrderInProgress(
					ServiceOrderTestBuilder.inStatus(ServiceOrderStatus.IN_PROGRESS).inventoryItems(lines));
			lines.forEach(this::givenTheStockOf);
			givenTheSavesSucceed();

			application.finishExecution(new FinishExecutionCommand(inProgress.getId(), EMPLOYEE_ID));

			ArgumentCaptor<InventoryItem> savedStock = ArgumentCaptor.forClass(InventoryItem.class);
			verify(inventoryItemService, times(2)).save(savedStock.capture());
			// Pelo id, o inverso da ordem das linhas: assim duas OS não travam uma à outra (ADR-0024)
			assertThat(savedStock.getAllValues()).extracting(InventoryItem::getId)
				.containsExactly(lines.get(1).getInventoryItemId(), lines.get(0).getInventoryItemId());
		}

		@Test
		void shouldKeepTheUsedPartsAsTheyAre() {
			ServiceOrderInventoryItem used = ServiceOrderTestBuilder
				.usedItem(ServiceOrderTestBuilder.reservedItem("Filtro", "30", "1"));
			ServiceOrder inProgress = givenAnOrderInProgress(
					ServiceOrderTestBuilder.inStatus(ServiceOrderStatus.IN_PROGRESS).inventoryItems(List.of(used)));
			givenTheSavesSucceed();

			ServiceOrder order = application.finishExecution(new FinishExecutionCommand(inProgress.getId(), EMPLOYEE_ID))
				.serviceOrder();

			assertThat(order.getInventoryItems()).containsExactly(used);
			verify(inventoryItemService, never()).findInventoryItem(any());
			verify(inventoryItemService, never()).save(any());
		}

		@Test
		void shouldPublishTheFinishingAndTheReleasesOnlyAfterTheOrderIsSaved() {
			ServiceOrder inProgress = givenAnOrderInProgress(
					ServiceOrderTestBuilder.inStatus(ServiceOrderStatus.IN_PROGRESS));
			ServiceOrderInventoryItem line = inProgress.getInventoryItems().getFirst();
			givenTheStockOf(line);
			givenTheSavesSucceed();

			ServiceOrder order = application.finishExecution(new FinishExecutionCommand(inProgress.getId(), EMPLOYEE_ID))
				.serviceOrder();

			InOrder inOrder = inOrder(transactionService, inventoryItemService, serviceOrderService,
					domainEventService);
			inOrder.verify(transactionService).inTransaction(any());
			inOrder.verify(inventoryItemService).save(any());
			inOrder.verify(serviceOrderService).save(order);
			inOrder.verify(domainEventService).publish(any());
			assertThat(publishedEvents(domainEventService))
				.containsExactly(new ExecutionFinished(order.getId(), EMPLOYEE_ID, LATER),
					new InventoryItemReservationReleased(order.getId(), line.getInventoryItemId(),
							line.getReservedQuantity(), LATER),
					new ServiceOrderStatusChanged(order.getId(), ServiceOrderStatus.IN_PROGRESS,
							ServiceOrderStatus.FINISHED, EMPLOYEE_ID, LATER));
		}

		@Test
		void shouldKeepTheOrderFinishedWhenTheCustomerCannotBeNotified() {
			ServiceOrder inProgress = givenAnOrderInProgress(
					ServiceOrderTestBuilder.inStatus(ServiceOrderStatus.IN_PROGRESS).inventoryItems(List.of()));
			givenTheSavesSucceed();
			when(domainEventService.publish(any())).thenReturn(false);

			FinishExecutionResult result = application
				.finishExecution(new FinishExecutionCommand(inProgress.getId(), EMPLOYEE_ID));

			assertThat(result.serviceOrder().getStatus()).isEqualTo(ServiceOrderStatus.FINISHED);
			assertThat(result.customerNotified()).isFalse();
		}

		@ParameterizedTest
		@EnumSource(value = ServiceOrderStatus.class, names = { "RECEIVED", "IN_DIAGNOSIS", "AWAITING_APPROVAL" })
		void shouldNotFinishAnOrderWhoseExecutionHasNotStarted(ServiceOrderStatus status) {
			ServiceOrder order = ServiceOrderTestBuilder.inStatus(status).build();
			givenTheOrder(order);

			assertInvalidTransition(() -> application.finishExecution(new FinishExecutionCommand(order.getId(), EMPLOYEE_ID)),
					status, ServiceOrderAction.FINISH_EXECUTION, "A execução ainda não foi iniciada.");
			verifyNoInteractions(transactionService, domainEventService);
		}

		@ParameterizedTest
		@CsvSource({ "FINISHED, APPROVED", "FINISHED, REJECTED", "DELIVERED, APPROVED" })
		void shouldNotFinishAnOrderTwice(ServiceOrderStatus status, QuoteStatus decision) {
			ServiceOrder order = ServiceOrderTestBuilder.inStatus(status, decision).build();
			givenTheOrder(order);

			assertInvalidTransition(() -> application.finishExecution(new FinishExecutionCommand(order.getId(), EMPLOYEE_ID)),
					status, ServiceOrderAction.FINISH_EXECUTION, "A OS já foi finalizada.");
			verifyNoInteractions(transactionService, domainEventService);
		}

		@Test
		void shouldNotFinishWhenAReservedPartIsMissingFromTheStock() {
			ServiceOrder inProgress = givenAnOrderInProgress(
					ServiceOrderTestBuilder.inStatus(ServiceOrderStatus.IN_PROGRESS));
			when(inventoryItemService.findInventoryItem(any())).thenReturn(Optional.empty());

			assertThatThrownBy(() -> application.finishExecution(new FinishExecutionCommand(inProgress.getId(), EMPLOYEE_ID)))
				.isInstanceOf(NotFoundException.class)
				.hasMessage("Peça/insumo não encontrada.");
			verifyNoInteractions(transactionService, domainEventService);
			verify(serviceOrderService, never()).save(any());
		}

	}

	@Nested
	class CalculateAverageExecutionTime {

		private static final Period DECEMBER = new Period(LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 31));

		@Test
		void shouldAverageTheExecutionsFinishedInThePeriod() {
			AverageExecutionTimeResult average = new AverageExecutionTimeResult(Duration.ofMinutes(90), 4);
			when(serviceOrderService.calculateAverageExecutionTime(DECEMBER)).thenReturn(average);

			assertThat(application.calculateAverageExecutionTime(new CalculateAverageExecutionTimeCommand(DECEMBER)))
				.isEqualTo(average);
			verifyNoInteractions(transactionService, domainEventService);
		}

		@Test
		void shouldNotRefuseAPeriodWithoutExecutedOrders() {
			when(serviceOrderService.calculateAverageExecutionTime(DECEMBER))
				.thenReturn(new AverageExecutionTimeResult(null, 0));

			AverageExecutionTimeResult result = application
				.calculateAverageExecutionTime(new CalculateAverageExecutionTimeCommand(DECEMBER));

			assertThat(result.averageExecutionTime()).isNull();
			assertThat(result.serviceOrderCount()).isZero();
		}

	}

}
