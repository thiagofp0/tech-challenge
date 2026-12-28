package com.techchallenge.autorepair.core.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.ZoneOffset;
import java.util.Arrays;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;
import java.util.stream.Stream;

import com.techchallenge.autorepair.core.domain.commands.serviceorder.AddInventoryItemCommand;
import com.techchallenge.autorepair.core.domain.commands.serviceorder.AddRequestedRepairJobCommand;
import com.techchallenge.autorepair.core.domain.commands.serviceorder.AddUnrequestedRepairJobCommand;
import com.techchallenge.autorepair.core.domain.commands.serviceorder.DeliverVehicleCommand;
import com.techchallenge.autorepair.core.domain.commands.serviceorder.FinishDiagnosisCommand;
import com.techchallenge.autorepair.core.domain.commands.serviceorder.FinishExecutionCommand;
import com.techchallenge.autorepair.core.domain.commands.serviceorder.ReleaseInventoryItemReservationCommand;
import com.techchallenge.autorepair.core.domain.commands.serviceorder.StartExecutionCommand;
import com.techchallenge.autorepair.core.domain.commands.serviceorder.UseInventoryItemCommand;
import com.techchallenge.autorepair.core.domain.entities.InventoryItem;
import com.techchallenge.autorepair.core.domain.entities.RepairJob;
import com.techchallenge.autorepair.core.domain.entities.ServiceOrder;
import com.techchallenge.autorepair.core.domain.entities.ServiceOrderTestBuilder;
import com.techchallenge.autorepair.core.domain.enums.InventoryItemType;
import com.techchallenge.autorepair.core.domain.enums.QuoteStatus;
import com.techchallenge.autorepair.core.domain.enums.ServiceOrderAction;
import com.techchallenge.autorepair.core.domain.enums.ServiceOrderStatus;
import com.techchallenge.autorepair.core.domain.enums.UnitOfMeasure;
import com.techchallenge.autorepair.core.domain.exceptions.InvalidServiceOrderTransitionException;
import com.techchallenge.autorepair.core.domain.valueobjects.Money;
import com.techchallenge.autorepair.core.domain.valueobjects.Quantity;
import com.techchallenge.autorepair.core.services.CustomerService;
import com.techchallenge.autorepair.core.services.DomainEventService;
import com.techchallenge.autorepair.core.services.InventoryItemService;
import com.techchallenge.autorepair.core.services.RepairJobService;
import com.techchallenge.autorepair.core.services.ServiceOrderService;
import com.techchallenge.autorepair.core.services.TransactionService;
import com.techchallenge.autorepair.core.services.VehicleService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

/**
 * A máquina de estados da OS inteira, de uma vez (ADR-0006, issues #33 e #34): cada comando
 * que move a OS, partindo de cada status, é aceito exatamente quando a tabela
 * {@link ServiceOrderAction} permite, e leva a OS ao status resultante da ação; em todas as
 * outras combinações é recusado com {@link InvalidServiceOrderTransitionException}, sem
 * gravar nada nem publicar eventos. Os comandos estão nas Applications de cada fase
 * (ADR-0032), e os testes de cada uma conferem o resto do estado novo.
 * <p>
 * Em {@code AWAITING_APPROVAL} a OS tem o orçamento aprovado, a condição a mais do início
 * da execução; o caso do orçamento pendente tem teste próprio.
 */
@ExtendWith(MockitoExtension.class)
// Cada combinação usa só parte dos Services: os que a transição recusada nem consulta ficam sem uso
@MockitoSettings(strictness = Strictness.LENIENT)
class ServiceOrderApplicationTransitionMatrixTest {

	private static final UUID EMPLOYEE_ID = UUID.randomUUID();

	private final RepairJob oilChange = new RepairJob(UUID.randomUUID(), "Troca de óleo", null,
			Money.of(new BigDecimal("120.00")), true, 1L);

	/** Estoque folgado: 100 em mãos, 50 reservados, o bastante para reservar e liberar. */
	private final InventoryItem oil = new InventoryItem(UUID.randomUUID(), "Óleo 5W30", null,
			InventoryItemType.SUPPLY, UnitOfMeasure.LITER, Money.of(new BigDecimal("45.50")), Quantity.of(100),
			Quantity.of(50), 1L);

	@Mock
	private ServiceOrderService serviceOrderService;

	@Mock
	private CustomerService customerService;

	@Mock
	private VehicleService vehicleService;

	@Mock
	private RepairJobService repairJobService;

	@Mock
	private InventoryItemService inventoryItemService;

	@Mock
	private TransactionService transactionService;

	@Mock
	private DomainEventService domainEventService;

	private ServiceOrderApplication serviceOrders;

	private DiagnosisApplication diagnosis;

	private ExecutionApplication execution;

	@BeforeEach
	void setUp() {
		// Depois de todos os marcos do ServiceOrderTestBuilder
		Clock clock = Clock.fixed(ServiceOrderTestBuilder.at(10), ZoneOffset.UTC);
		serviceOrders = new ServiceOrderApplication(serviceOrderService, customerService, vehicleService,
				domainEventService, clock);
		diagnosis = new DiagnosisApplication(serviceOrderService, repairJobService, inventoryItemService,
				transactionService, domainEventService, clock);
		execution = new ExecutionApplication(serviceOrderService, inventoryItemService, transactionService,
				domainEventService, clock);
		when(repairJobService.findRepairJob(oilChange.getId())).thenReturn(Optional.of(oilChange));
		when(inventoryItemService.findInventoryItem(any())).thenReturn(Optional.of(oil));
		when(transactionService.inTransaction(any()))
			.thenAnswer(invocation -> invocation.<Supplier<?>>getArgument(0).get());
		when(serviceOrderService.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
		when(inventoryItemService.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
	}

	/** Todas as combinações ação × status (9 × 6). */
	static Stream<Arguments> everyActionFromEveryStatus() {
		return Arrays.stream(ServiceOrderAction.values())
			.flatMap(action -> Arrays.stream(ServiceOrderStatus.values()).map(status -> Arguments.of(action, status)));
	}

	@ParameterizedTest(name = "{0} a partir de {1}")
	@MethodSource("everyActionFromEveryStatus")
	void shouldMoveTheOrderOnlyWhereTheStateMachineAllows(ServiceOrderAction action, ServiceOrderStatus status) {
		ServiceOrder order = givenAnOrderIn(status);

		if (action.isAllowedFrom(status)) {
			ServiceOrder moved = perform(action, order);

			assertThat(moved.getId()).isEqualTo(order.getId());
			assertThat(moved.getStatus()).isEqualTo(action.getResultingStatus());
			verify(serviceOrderService).save(moved);
			verify(domainEventService).publish(any());
		}
		else {
			assertThatThrownBy(() -> perform(action, order)).isInstanceOfSatisfying(
					InvalidServiceOrderTransitionException.class, refused -> {
						assertThat(refused.getCurrentStatus()).isEqualTo(status);
						assertThat(refused.getAttemptedAction()).isEqualTo(action);
					});
			verify(serviceOrderService, never()).save(any());
			verify(inventoryItemService, never()).save(any());
			verifyNoInteractions(transactionService, domainEventService);
		}
	}

	private ServiceOrder givenAnOrderIn(ServiceOrderStatus status) {
		ServiceOrderTestBuilder builder = ServiceOrderTestBuilder.inStatus(status);
		if (status == ServiceOrderStatus.AWAITING_APPROVAL) {
			builder.quoteStatus(QuoteStatus.APPROVED);
		}
		ServiceOrder order = builder.build();
		when(serviceOrderService.findServiceOrder(order.getId())).thenReturn(Optional.of(order));
		return order;
	}

	/** A peça/insumo da OS; uma OS recebida ainda não tem nenhuma, e a ação é recusada antes de procurá-la. */
	private static UUID itemOn(ServiceOrder order) {
		return order.getInventoryItems().isEmpty() ? UUID.randomUUID()
				: order.getInventoryItems().getFirst().getInventoryItemId();
	}

	private ServiceOrder perform(ServiceOrderAction action, ServiceOrder order) {
		UUID id = order.getId();
		return switch (action) {
			case ADD_REQUESTED_REPAIR_JOB -> diagnosis
				.addRequestedRepairJob(new AddRequestedRepairJobCommand(id, oilChange.getId(), 1, EMPLOYEE_ID));
			case ADD_UNREQUESTED_REPAIR_JOB -> diagnosis
				.addUnrequestedRepairJob(new AddUnrequestedRepairJobCommand(id, oilChange.getId(), 1, EMPLOYEE_ID));
			case ADD_INVENTORY_ITEM -> diagnosis
				.addInventoryItem(new AddInventoryItemCommand(id, oil.getId(), Quantity.of(1), EMPLOYEE_ID));
			case FINISH_DIAGNOSIS -> diagnosis.finishDiagnosis(new FinishDiagnosisCommand(id, EMPLOYEE_ID))
				.serviceOrder();
			case START_EXECUTION -> execution.startExecution(new StartExecutionCommand(id, EMPLOYEE_ID));
			case USE_INVENTORY_ITEM -> execution
				.useInventoryItem(new UseInventoryItemCommand(id, itemOn(order), Quantity.of(1), EMPLOYEE_ID));
			case RELEASE_INVENTORY_ITEM_RESERVATION -> execution.releaseInventoryItemReservation(
					new ReleaseInventoryItemReservationCommand(id, itemOn(order), EMPLOYEE_ID));
			case FINISH_EXECUTION -> execution.finishExecution(new FinishExecutionCommand(id, EMPLOYEE_ID))
				.serviceOrder();
			case DELIVER_VEHICLE -> serviceOrders.deliverVehicle(new DeliverVehicleCommand(id, EMPLOYEE_ID));
		};
	}

}
