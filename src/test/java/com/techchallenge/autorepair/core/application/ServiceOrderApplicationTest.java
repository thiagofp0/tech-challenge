package com.techchallenge.autorepair.core.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.lenient;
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
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;

import com.techchallenge.autorepair.core.domain.base.events.DomainEvent;
import com.techchallenge.autorepair.core.domain.base.query.pagination.Page;
import com.techchallenge.autorepair.core.domain.base.query.pagination.Pagination;
import com.techchallenge.autorepair.core.domain.commands.serviceorder.AddInventoryItemCommand;
import com.techchallenge.autorepair.core.domain.commands.serviceorder.AddRequestedRepairJobCommand;
import com.techchallenge.autorepair.core.domain.commands.serviceorder.AddUnrequestedRepairJobCommand;
import com.techchallenge.autorepair.core.domain.commands.serviceorder.CheckServiceOrderStatusCommand;
import com.techchallenge.autorepair.core.domain.commands.serviceorder.DecideQuoteCommand;
import com.techchallenge.autorepair.core.domain.commands.serviceorder.DeliverVehicleCommand;
import com.techchallenge.autorepair.core.domain.commands.serviceorder.FinishDiagnosisCommand;
import com.techchallenge.autorepair.core.domain.commands.serviceorder.FinishExecutionCommand;
import com.techchallenge.autorepair.core.domain.commands.serviceorder.OpenServiceOrderCommand;
import com.techchallenge.autorepair.core.domain.commands.serviceorder.ReleaseInventoryItemReservationCommand;
import com.techchallenge.autorepair.core.domain.commands.serviceorder.ReviewQuoteCommand;
import com.techchallenge.autorepair.core.domain.commands.serviceorder.SearchServiceOrdersCommand;
import com.techchallenge.autorepair.core.domain.commands.serviceorder.StartExecutionCommand;
import com.techchallenge.autorepair.core.domain.commands.serviceorder.UseInventoryItemCommand;
import com.techchallenge.autorepair.core.domain.commands.serviceorder.ViewServiceOrderDetailsCommand;
import com.techchallenge.autorepair.core.domain.entities.Customer;
import com.techchallenge.autorepair.core.domain.entities.InventoryItem;
import com.techchallenge.autorepair.core.domain.entities.RepairJob;
import com.techchallenge.autorepair.core.domain.entities.ServiceOrder;
import com.techchallenge.autorepair.core.domain.entities.ServiceOrderInventoryItem;
import com.techchallenge.autorepair.core.domain.entities.ServiceOrderRepairJob;
import com.techchallenge.autorepair.core.domain.entities.ServiceOrderStatusChange;
import com.techchallenge.autorepair.core.domain.entities.ServiceOrderTestBuilder;
import com.techchallenge.autorepair.core.domain.entities.Vehicle;
import com.techchallenge.autorepair.core.domain.enums.DocumentType;
import com.techchallenge.autorepair.core.domain.enums.InventoryItemType;
import com.techchallenge.autorepair.core.domain.enums.InventoryItemUsageStatus;
import com.techchallenge.autorepair.core.domain.enums.QuoteStatus;
import com.techchallenge.autorepair.core.domain.enums.ServiceOrderAction;
import com.techchallenge.autorepair.core.domain.enums.ServiceOrderStatus;
import com.techchallenge.autorepair.core.domain.enums.UnitOfMeasure;
import com.techchallenge.autorepair.core.domain.events.DiagnosisFinished;
import com.techchallenge.autorepair.core.domain.events.ExecutionFinished;
import com.techchallenge.autorepair.core.domain.events.ExecutionStarted;
import com.techchallenge.autorepair.core.domain.events.InventoryItemReservationReleased;
import com.techchallenge.autorepair.core.domain.events.InventoryItemReserved;
import com.techchallenge.autorepair.core.domain.events.InventoryItemStockDeducted;
import com.techchallenge.autorepair.core.domain.events.InventoryItemUsed;
import com.techchallenge.autorepair.core.domain.events.QuoteApproved;
import com.techchallenge.autorepair.core.domain.events.QuoteGenerated;
import com.techchallenge.autorepair.core.domain.events.QuoteRejected;
import com.techchallenge.autorepair.core.domain.events.RequestedRepairJobAdded;
import com.techchallenge.autorepair.core.domain.events.ServiceOrderOpened;
import com.techchallenge.autorepair.core.domain.events.ServiceOrderStatusChanged;
import com.techchallenge.autorepair.core.domain.events.UnrequestedRepairJobAdded;
import com.techchallenge.autorepair.core.domain.events.VehicleDelivered;
import com.techchallenge.autorepair.core.domain.exceptions.DomainException;
import com.techchallenge.autorepair.core.domain.exceptions.InsufficientStockException;
import com.techchallenge.autorepair.core.domain.exceptions.InvalidServiceOrderTransitionException;
import com.techchallenge.autorepair.core.domain.exceptions.NotFoundException;
import com.techchallenge.autorepair.core.domain.valueobjects.CustomerDocument;
import com.techchallenge.autorepair.core.domain.valueobjects.Email;
import com.techchallenge.autorepair.core.domain.valueobjects.LicensePlate;
import com.techchallenge.autorepair.core.domain.valueobjects.ModelYear;
import com.techchallenge.autorepair.core.domain.valueobjects.Money;
import com.techchallenge.autorepair.core.domain.valueobjects.PhoneNumber;
import com.techchallenge.autorepair.core.domain.valueobjects.Quantity;
import com.techchallenge.autorepair.core.services.CustomerService;
import com.techchallenge.autorepair.core.services.InventoryItemService;
import com.techchallenge.autorepair.core.services.DomainEventService;
import com.techchallenge.autorepair.core.services.RepairJobService;
import com.techchallenge.autorepair.core.services.ServiceOrderService;
import com.techchallenge.autorepair.core.services.TransactionService;
import com.techchallenge.autorepair.core.services.VehicleService;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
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
class ServiceOrderApplicationTest {

	private static final Instant NOW = Instant.parse("2026-12-19T13:00:00Z");
	private static final UUID CUSTOMER_ID = UUID.randomUUID();
	private static final UUID VEHICLE_ID = UUID.randomUUID();
	private static final UUID EMPLOYEE_ID = UUID.randomUUID();
	private static final CustomerDocument DOCUMENT = CustomerDocument.of(DocumentType.CPF, "52998224725");
	private static final LicensePlate PLATE = LicensePlate.of("ABC1D23");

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

	private ServiceOrderApplication application;

	@BeforeEach
	void setUp() {
		application = new ServiceOrderApplication(serviceOrderService, customerService, vehicleService,
				repairJobService, inventoryItemService, transactionService, domainEventService,
				Clock.fixed(NOW, ZoneOffset.UTC));
	}

	private static OpenServiceOrderCommand openCommand() {
		return new OpenServiceOrderCommand(DOCUMENT, PLATE, "Barulho ao frear", EMPLOYEE_ID);
	}

	private void givenCustomerIsRegistered() {
		when(customerService.findCustomerIdByDocument(DOCUMENT)).thenReturn(Optional.of(CUSTOMER_ID));
	}

	/** Os eventos que o comando publicou, na ordem, depois de gravar (ADR-0031). */
	@SuppressWarnings("unchecked")
	private List<DomainEvent> publishedEvents() {
		ArgumentCaptor<List<DomainEvent>> events = ArgumentCaptor.forClass(List.class);
		verify(domainEventService).publish(events.capture());
		return events.getValue();
	}

	private void givenVehicleIsRegisteredFor(UUID ownerId) {
		when(vehicleService.findVehicleIdByLicensePlate(PLATE)).thenReturn(Optional.of(VEHICLE_ID));
		when(vehicleService.findVehicle(VEHICLE_ID))
			.thenReturn(Optional.of(new Vehicle(VEHICLE_ID, ownerId, PLATE, "Fiat", "Argo", ModelYear.of(2022), 0L)));
	}

	@Nested
	class OpenServiceOrder {

		@Test
		void shouldOpenTheServiceOrderAsReceivedForTheCustomerAndTheVehicle() {
			givenCustomerIsRegistered();
			givenVehicleIsRegisteredFor(CUSTOMER_ID);
			when(serviceOrderService.hasOpenServiceOrder(VEHICLE_ID)).thenReturn(false);
			when(serviceOrderService.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

			ServiceOrder order = application.openServiceOrder(openCommand());

			assertThat(order.getId()).isNotNull();
			assertThat(order.getCustomerId()).isEqualTo(CUSTOMER_ID);
			assertThat(order.getVehicleId()).isEqualTo(VEHICLE_ID);
			assertThat(order.getStatus()).isEqualTo(ServiceOrderStatus.RECEIVED);
			assertThat(order.getNotes()).isEqualTo("Barulho ao frear");
			assertThat(order.getOpenedAt()).isEqualTo(NOW);
			assertThat(order.getStatusHistory()).singleElement().satisfies(opening -> {
				assertThat(opening.getFromStatus()).isNull();
				assertThat(opening.getToStatus()).isEqualTo(ServiceOrderStatus.RECEIVED);
				assertThat(opening.getChangedAt()).isEqualTo(NOW);
				assertThat(opening.getChangedBy()).isEqualTo(EMPLOYEE_ID);
			});
			verify(serviceOrderService).save(order);
		}

		@Test
		void shouldPublishThatTheOrderWasOpenedAndReceivedAfterSavingIt() {
			givenCustomerIsRegistered();
			givenVehicleIsRegisteredFor(CUSTOMER_ID);
			when(serviceOrderService.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

			ServiceOrder order = application.openServiceOrder(openCommand());

			InOrder inOrder = inOrder(serviceOrderService, domainEventService);
			inOrder.verify(serviceOrderService).save(order);
			inOrder.verify(domainEventService).publish(any());
			assertThat(publishedEvents()).containsExactly(
					new ServiceOrderOpened(order.getId(), CUSTOMER_ID, VEHICLE_ID, EMPLOYEE_ID, NOW),
					new ServiceOrderStatusChanged(order.getId(), null, ServiceOrderStatus.RECEIVED, EMPLOYEE_ID, NOW));
		}

		@Test
		void shouldNotOpenServiceOrderWhenCustomerIsNotRegistered() {
			when(customerService.findCustomerIdByDocument(DOCUMENT)).thenReturn(Optional.empty());

			assertThatThrownBy(() -> application.openServiceOrder(openCommand()))
				.isInstanceOf(NotFoundException.class)
				.hasMessage("Cliente não encontrado. Cadastre o cliente antes de abrir a OS.");
			verify(serviceOrderService, never()).save(any());
		}

		@Test
		void shouldNotOpenServiceOrderWhenVehicleIsNotRegistered() {
			givenCustomerIsRegistered();
			when(vehicleService.findVehicleIdByLicensePlate(PLATE)).thenReturn(Optional.empty());

			assertThatThrownBy(() -> application.openServiceOrder(openCommand()))
				.isInstanceOf(NotFoundException.class)
				.hasMessage("Veículo não encontrado. Cadastre o veículo antes de abrir a OS.");
			verify(serviceOrderService, never()).save(any());
		}

		@Test
		void shouldNotOpenServiceOrderWhenVehicleIsDeletedAfterThePlateSearch() {
			givenCustomerIsRegistered();
			when(vehicleService.findVehicleIdByLicensePlate(PLATE)).thenReturn(Optional.of(VEHICLE_ID));
			when(vehicleService.findVehicle(VEHICLE_ID)).thenReturn(Optional.empty());

			assertThatThrownBy(() -> application.openServiceOrder(openCommand()))
				.isInstanceOf(NotFoundException.class)
				.hasMessage("Veículo não encontrado. Cadastre o veículo antes de abrir a OS.");
			verify(serviceOrderService, never()).save(any());
		}

		@Test
		void shouldNotOpenServiceOrderWhenVehicleBelongsToAnotherCustomer() {
			givenCustomerIsRegistered();
			givenVehicleIsRegisteredFor(UUID.randomUUID());

			assertThatThrownBy(() -> application.openServiceOrder(openCommand()))
				.isInstanceOf(DomainException.class)
				.hasMessage("O veículo com esta placa pertence a outro cliente. "
						+ "Faça a transferência do veículo antes de abrir a OS.");
			verify(serviceOrderService, never()).save(any());
		}

		@Test
		void shouldNotOpenServiceOrderWhenVehicleAlreadyHasAnOpenOne() {
			givenCustomerIsRegistered();
			givenVehicleIsRegisteredFor(CUSTOMER_ID);
			when(serviceOrderService.hasOpenServiceOrder(VEHICLE_ID)).thenReturn(true);

			assertThatThrownBy(() -> application.openServiceOrder(openCommand()))
				.isInstanceOf(DomainException.class)
				.hasMessage("O veículo já tem uma OS em aberto.");
			verify(serviceOrderService, never()).save(any());
		}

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
			assertThat(publishedEvents()).containsExactly(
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
			assertThat(publishedEvents()).as("sem mudança de status, só o serviço adicionado")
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
			assertThat(publishedEvents()).containsExactly(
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
			assertThat(publishedEvents()).containsExactly(new DiagnosisFinished(id, EMPLOYEE_ID, NOW),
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

	/** Um token no formato gerado no e-mail: 43 caracteres base64url. */
	private static final String DECISION_TOKEN = "Ab1-_Ab1-_Ab1-_Ab1-_Ab1-_Ab1-_Ab1-_Ab1-_Ab1";

	/** O token do e-mail aponta para a OS. */
	private void givenTheDecisionTokenOf(ServiceOrder order) {
		when(serviceOrderService.findServiceOrderIdByQuoteDecisionToken(DECISION_TOKEN))
			.thenReturn(Optional.of(order.getId()));
		when(serviceOrderService.findServiceOrder(order.getId())).thenReturn(Optional.of(order));
	}

	private static ServiceOrder awaitingApproval(QuoteStatus quoteStatus) {
		return ServiceOrderTestBuilder.inStatus(ServiceOrderStatus.AWAITING_APPROVAL)
			.customerId(CUSTOMER_ID)
			.vehicleId(VEHICLE_ID)
			.quoteStatus(quoteStatus)
			.version(4L)
			.build();
	}

	@Nested
	class ReviewQuote {

		@Test
		void shouldShowTheOrderTheCustomerAndTheVehicleOfTheDecisionLink() {
			ServiceOrder order = awaitingApproval(QuoteStatus.PENDING);
			givenTheDecisionTokenOf(order);
			Customer customer = new Customer(CUSTOMER_ID, "Maria Silva", DOCUMENT, Email.of("maria@exemplo.com"),
					PhoneNumber.of("11987654321"), 0L);
			Vehicle vehicle = new Vehicle(VEHICLE_ID, CUSTOMER_ID, PLATE, "Fiat", "Argo", ModelYear.of(2022), 0L);
			when(customerService.findCustomer(CUSTOMER_ID)).thenReturn(Optional.of(customer));
			when(vehicleService.findVehicle(VEHICLE_ID)).thenReturn(Optional.of(vehicle));

			QuoteReview review = application.reviewQuote(new ReviewQuoteCommand(DECISION_TOKEN));

			assertThat(review.serviceOrder()).isSameAs(order);
			assertThat(review.customer()).isSameAs(customer);
			assertThat(review.vehicle()).isSameAs(vehicle);
			verify(serviceOrderService, never()).save(any());
			verifyNoInteractions(transactionService, inventoryItemService);
		}

		@Test
		void shouldNotShowAQuoteForAnUnknownDecisionToken() {
			when(serviceOrderService.findServiceOrderIdByQuoteDecisionToken(DECISION_TOKEN)).thenReturn(Optional.empty());

			assertThatThrownBy(() -> application.reviewQuote(new ReviewQuoteCommand(DECISION_TOKEN)))
				.isInstanceOf(NotFoundException.class)
				.hasMessage("Link de decisão inválido.");
		}

		@Test
		void shouldNotShowTheQuoteWhenTheCustomerOfTheOrderIsMissing() {
			givenTheDecisionTokenOf(awaitingApproval(QuoteStatus.PENDING));
			when(customerService.findCustomer(CUSTOMER_ID)).thenReturn(Optional.empty());

			assertThatThrownBy(() -> application.reviewQuote(new ReviewQuoteCommand(DECISION_TOKEN)))
				.isInstanceOf(NotFoundException.class)
				.hasMessage("Cliente da OS não encontrado.");
		}

		@Test
		void shouldNotShowTheQuoteWhenTheVehicleOfTheOrderIsMissing() {
			givenTheDecisionTokenOf(awaitingApproval(QuoteStatus.PENDING));
			when(customerService.findCustomer(CUSTOMER_ID)).thenReturn(Optional.of(new Customer(CUSTOMER_ID,
					"Maria Silva", DOCUMENT, Email.of("maria@exemplo.com"), PhoneNumber.of("11987654321"), 0L)));
			when(vehicleService.findVehicle(VEHICLE_ID)).thenReturn(Optional.empty());

			assertThatThrownBy(() -> application.reviewQuote(new ReviewQuoteCommand(DECISION_TOKEN)))
				.isInstanceOf(NotFoundException.class)
				.hasMessage("Veículo da OS não encontrado.");
		}

	}

	@Nested
	class DecideQuote {

		/** A peça/insumo do estoque reservada pela linha da OS: 10 em mãos, 6 reservados (4,5 desta OS). */
		private InventoryItem stockOf(ServiceOrderInventoryItem line) {
			return new InventoryItem(line.getInventoryItemId(), line.getName(), null, InventoryItemType.SUPPLY,
					UnitOfMeasure.LITER, line.getUnitPrice(), Quantity.of(10), Quantity.of(6), 3L);
		}

		/** A transação roda o trabalho e as gravações devolvem o que receberam. */
		private void givenTheSavesSucceed() {
			lenient().when(transactionService.inTransaction(any()))
				.thenAnswer(invocation -> invocation.<Supplier<?>>getArgument(0).get());
			when(serviceOrderService.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
			lenient().when(inventoryItemService.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
		}

		@Test
		void shouldRecordTheApprovalAndKeepTheOrderAwaitingTheExecution() {
			ServiceOrder pending = awaitingApproval(QuoteStatus.PENDING);
			givenTheDecisionTokenOf(pending);
			givenTheSavesSucceed();

			ServiceOrder order = application.decideQuote(new DecideQuoteCommand(DECISION_TOKEN, QuoteStatus.APPROVED));

			assertThat(order.getStatus()).isEqualTo(ServiceOrderStatus.AWAITING_APPROVAL);
			assertThat(order.getQuote()).hasValueSatisfying(quote -> {
				assertThat(quote.getStatus()).isEqualTo(QuoteStatus.APPROVED);
				assertThat(quote.getDecidedAt()).isEqualTo(NOW);
				assertThat(quote.getTotalAmount()).isEqualTo(pending.getQuote().orElseThrow().getTotalAmount());
				assertThat(quote.getGeneratedAt()).isEqualTo(pending.getQuote().orElseThrow().getGeneratedAt());
			});
			assertThat(order.getInventoryItems()).isEqualTo(pending.getInventoryItems())
				.allMatch(ServiceOrderInventoryItem::isReserved);
			assertThat(order.getFinishedAt()).isNull();
			assertThat(order.getStatusHistory()).as("a aprovação não muda o status")
				.isEqualTo(pending.getStatusHistory());
			assertThat(order.getVersion()).isEqualTo(4L);
			verify(serviceOrderService).save(order);
			verifyNoInteractions(transactionService, inventoryItemService);
			// A OS aprovada ainda vai ser executada: só a aprovação, sem mudança de status
			assertThat(publishedEvents()).containsExactly(new QuoteApproved(order.getId(), NOW));
		}

		@Test
		void shouldFinishTheOrderAndReleaseEveryReservationWhenTheQuoteIsRejected() {
			ServiceOrder pending = awaitingApproval(QuoteStatus.PENDING);
			ServiceOrderInventoryItem line = pending.getInventoryItems().getFirst();
			InventoryItem stock = stockOf(line);
			givenTheDecisionTokenOf(pending);
			when(inventoryItemService.findInventoryItem(stock.getId())).thenReturn(Optional.of(stock));
			givenTheSavesSucceed();

			ServiceOrder order = application.decideQuote(new DecideQuoteCommand(DECISION_TOKEN, QuoteStatus.REJECTED));

			assertThat(order.getStatus()).isEqualTo(ServiceOrderStatus.FINISHED);
			assertThat(order.getFinishedAt()).isEqualTo(NOW);
			assertThat(order.getExecutionStartedAt()).isNull();
			// A reprovação é do cliente, pelo link do e-mail: a transição não tem funcionário
			assertTransitionAdded(pending, order, ServiceOrderStatus.FINISHED, NOW, null);
			assertThat(order.getQuote()).hasValueSatisfying(quote -> {
				assertThat(quote.getStatus()).isEqualTo(QuoteStatus.REJECTED);
				assertThat(quote.getDecidedAt()).isEqualTo(NOW);
			});
			assertThat(order.getInventoryItems()).singleElement().satisfies(released -> {
				assertThat(released.getId()).isEqualTo(line.getId());
				assertThat(released.getUsageStatus()).isEqualTo(InventoryItemUsageStatus.RELEASED);
				assertThat(released.getReservedQuantity()).isEqualTo(line.getReservedQuantity());
				assertThat(released.getUsedQuantity()).isNull();
				assertThat(released.getResolvedAt()).isEqualTo(NOW);
			});
			ArgumentCaptor<InventoryItem> savedStock = ArgumentCaptor.forClass(InventoryItem.class);
			InOrder inOrder = inOrder(transactionService, inventoryItemService, serviceOrderService);
			inOrder.verify(transactionService).inTransaction(any());
			inOrder.verify(inventoryItemService).save(savedStock.capture());
			inOrder.verify(serviceOrderService).save(order);
			// 6 reservados − 4,5 desta OS; os 10 em mãos não mudam
			assertThat(savedStock.getValue().getReservedQuantity()).isEqualTo(Quantity.of(new BigDecimal("1.5")));
			assertThat(savedStock.getValue().getOnHandQuantity()).isEqualTo(Quantity.of(10));
			assertThat(savedStock.getValue().getVersion()).isEqualTo(3L);
		}

		@Test
		void shouldFinishARejectedOrderWithoutPartsWithoutTouchingTheStock() {
			ServiceOrder pending = ServiceOrderTestBuilder.inStatus(ServiceOrderStatus.AWAITING_APPROVAL)
				.customerId(CUSTOMER_ID)
				.vehicleId(VEHICLE_ID)
				.inventoryItems(List.of())
				.build();
			givenTheDecisionTokenOf(pending);
			givenTheSavesSucceed();

			ServiceOrder order = application.decideQuote(new DecideQuoteCommand(DECISION_TOKEN, QuoteStatus.REJECTED));

			assertThat(order.getStatus()).isEqualTo(ServiceOrderStatus.FINISHED);
			verify(inventoryItemService, never()).save(any());
		}

		@Test
		void shouldPublishTheRejectionTheReleasesAndTheFinishingOnlyAfterTheRejectionIsSaved() {
			ServiceOrder pending = awaitingApproval(QuoteStatus.PENDING);
			ServiceOrderInventoryItem line = pending.getInventoryItems().getFirst();
			givenTheDecisionTokenOf(pending);
			when(inventoryItemService.findInventoryItem(line.getInventoryItemId()))
				.thenReturn(Optional.of(stockOf(line)));
			givenTheSavesSucceed();

			ServiceOrder order = application.decideQuote(new DecideQuoteCommand(DECISION_TOKEN, QuoteStatus.REJECTED));

			InOrder inOrder = inOrder(transactionService, serviceOrderService, domainEventService);
			inOrder.verify(transactionService).inTransaction(any());
			inOrder.verify(serviceOrderService).save(order);
			inOrder.verify(domainEventService).publish(any());
			// A reprovação é do cliente: a mudança para Finalizada não tem funcionário
			assertThat(publishedEvents()).containsExactly(new QuoteRejected(order.getId(), NOW),
					new InventoryItemReservationReleased(order.getId(), line.getInventoryItemId(),
							line.getReservedQuantity(), NOW),
					new ServiceOrderStatusChanged(order.getId(), ServiceOrderStatus.AWAITING_APPROVAL,
							ServiceOrderStatus.FINISHED, null, NOW));
		}

		@Test
		void shouldKeepTheOrderFinishedWhenTheCustomerCannotBeNotified() {
			ServiceOrder pending = ServiceOrderTestBuilder.inStatus(ServiceOrderStatus.AWAITING_APPROVAL)
				.customerId(CUSTOMER_ID)
				.vehicleId(VEHICLE_ID)
				.inventoryItems(List.of())
				.build();
			givenTheDecisionTokenOf(pending);
			givenTheSavesSucceed();
			when(domainEventService.publish(any())).thenReturn(false);

			ServiceOrder order = application.decideQuote(new DecideQuoteCommand(DECISION_TOKEN, QuoteStatus.REJECTED));

			assertThat(order.getStatus()).isEqualTo(ServiceOrderStatus.FINISHED);
			assertThat(order.getQuote().orElseThrow().getStatus()).isEqualTo(QuoteStatus.REJECTED);
		}

		@Test
		void shouldNotDecideWithAnUnknownDecisionToken() {
			when(serviceOrderService.findServiceOrderIdByQuoteDecisionToken(DECISION_TOKEN)).thenReturn(Optional.empty());

			assertThatThrownBy(
					() -> application.decideQuote(new DecideQuoteCommand(DECISION_TOKEN, QuoteStatus.APPROVED)))
				.isInstanceOf(NotFoundException.class)
				.hasMessage("Link de decisão inválido.");
			verify(serviceOrderService, never()).save(any());
		}

		@ParameterizedTest
		@CsvSource({ "APPROVED, APPROVED, O orçamento desta OS já foi aprovado.",
				"APPROVED, REJECTED, O orçamento desta OS já foi aprovado.",
				"REJECTED, APPROVED, O orçamento desta OS já foi reprovado.",
				"REJECTED, REJECTED, O orçamento desta OS já foi reprovado." })
		void shouldNotDecideAQuoteThatWasAlreadyDecided(QuoteStatus previous, QuoteStatus decision, String message) {
			ServiceOrder decided = previous == QuoteStatus.APPROVED ? awaitingApproval(QuoteStatus.APPROVED)
					: ServiceOrderTestBuilder.inStatus(ServiceOrderStatus.FINISHED, QuoteStatus.REJECTED).build();
			givenTheDecisionTokenOf(decided);

			assertThatThrownBy(() -> application.decideQuote(new DecideQuoteCommand(DECISION_TOKEN, decision)))
				.isInstanceOf(DomainException.class)
				.hasMessage(message);
			verify(serviceOrderService, never()).save(any());
			verifyNoInteractions(transactionService, inventoryItemService, domainEventService);
		}

		@Test
		void shouldNotDecideWhenTheOrderHasNoQuote() {
			givenTheDecisionTokenOf(ServiceOrderTestBuilder.inStatus(ServiceOrderStatus.IN_DIAGNOSIS).build());

			assertThatThrownBy(
					() -> application.decideQuote(new DecideQuoteCommand(DECISION_TOKEN, QuoteStatus.APPROVED)))
				.isInstanceOf(NotFoundException.class)
				.hasMessage("Link de decisão inválido.");
		}

		@Test
		void shouldNotRejectWhenAReservedPartIsMissingFromTheStock() {
			ServiceOrder pending = awaitingApproval(QuoteStatus.PENDING);
			givenTheDecisionTokenOf(pending);
			when(inventoryItemService.findInventoryItem(any())).thenReturn(Optional.empty());

			assertThatThrownBy(
					() -> application.decideQuote(new DecideQuoteCommand(DECISION_TOKEN, QuoteStatus.REJECTED)))
				.isInstanceOf(NotFoundException.class)
				.hasMessage("Peça/insumo não encontrada.");
			verifyNoInteractions(transactionService);
			verify(serviceOrderService, never()).save(any());
		}

	}

	/** Depois de todos os marcos do {@link ServiceOrderTestBuilder}, para a execução e a entrega. */
	private static final Instant LATER = ServiceOrderTestBuilder.at(10);

	/** Os casos de uso com o relógio em {@link #LATER}. */
	private void givenTheClockIsAfterEveryMilestone() {
		application = new ServiceOrderApplication(serviceOrderService, customerService, vehicleService,
				repairJobService, inventoryItemService, transactionService, domainEventService,
				Clock.fixed(LATER, ZoneOffset.UTC));
	}

	private void givenTheOrder(ServiceOrder order) {
		when(serviceOrderService.findServiceOrder(order.getId())).thenReturn(Optional.of(order));
	}

	@Nested
	class StartExecution {

		@BeforeEach
		void setUp() {
			givenTheClockIsAfterEveryMilestone();
		}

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
			assertThat(publishedEvents()).containsExactly(new ExecutionStarted(order.getId(), EMPLOYEE_ID, LATER),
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

		@BeforeEach
		void setUp() {
			givenTheClockIsAfterEveryMilestone();
		}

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
			assertThat(publishedEvents()).containsExactly(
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
			assertThat(publishedEvents()).containsExactly(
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
			assertThat(publishedEvents()).containsExactly(new InventoryItemReservationReleased(order.getId(),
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

		@BeforeEach
		void setUp() {
			givenTheClockIsAfterEveryMilestone();
		}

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
			assertThat(publishedEvents()).containsExactly(new ExecutionFinished(order.getId(), EMPLOYEE_ID, LATER),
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
	class DeliverVehicle {

		@BeforeEach
		void setUp() {
			givenTheClockIsAfterEveryMilestone();
		}

		@ParameterizedTest
		@EnumSource(value = QuoteStatus.class, names = { "APPROVED", "REJECTED" })
		void shouldDeliverTheVehicleOfAFinishedOrder(QuoteStatus decision) {
			ServiceOrder finished = ServiceOrderTestBuilder.inStatus(ServiceOrderStatus.FINISHED, decision)
				.version(8L)
				.build();
			givenTheOrder(finished);
			when(serviceOrderService.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

			ServiceOrder order = application.deliverVehicle(new DeliverVehicleCommand(finished.getId(), EMPLOYEE_ID));

			assertThat(order.getStatus()).isEqualTo(ServiceOrderStatus.DELIVERED);
			assertThat(order.getDeliveredAt()).isEqualTo(LATER);
			assertThat(order.getFinishedAt()).isEqualTo(finished.getFinishedAt());
			assertThat(order.getExecutionStartedAt()).isEqualTo(finished.getExecutionStartedAt());
			assertThat(order.getExecutionFinishedAt()).isEqualTo(finished.getExecutionFinishedAt());
			assertThat(order.getInventoryItems()).isEqualTo(finished.getInventoryItems());
			assertTransitionAdded(finished, order, ServiceOrderStatus.DELIVERED, LATER, EMPLOYEE_ID);
			assertThat(order.getVersion()).isEqualTo(8L);
			InOrder inOrder = inOrder(serviceOrderService, domainEventService);
			inOrder.verify(serviceOrderService).save(order);
			inOrder.verify(domainEventService).publish(any());
			verifyNoInteractions(transactionService, inventoryItemService);
			assertThat(publishedEvents()).containsExactly(new VehicleDelivered(order.getId(), EMPLOYEE_ID, LATER),
					new ServiceOrderStatusChanged(order.getId(), ServiceOrderStatus.FINISHED,
							ServiceOrderStatus.DELIVERED, EMPLOYEE_ID, LATER));
		}

		@ParameterizedTest
		@EnumSource(value = ServiceOrderStatus.class, names = { "RECEIVED", "IN_DIAGNOSIS", "AWAITING_APPROVAL",
				"IN_PROGRESS" })
		void shouldNotDeliverTheVehicleBeforeTheOrderIsFinished(ServiceOrderStatus status) {
			ServiceOrder order = ServiceOrderTestBuilder.inStatus(status).build();
			givenTheOrder(order);

			assertInvalidTransition(() -> application.deliverVehicle(new DeliverVehicleCommand(order.getId(), EMPLOYEE_ID)),
					status, ServiceOrderAction.DELIVER_VEHICLE,
					"O veículo só pode ser entregue depois de a OS ser finalizada.");
			verify(serviceOrderService, never()).save(any());
		}

		@Test
		void shouldNotDeliverTheVehicleTwice() {
			ServiceOrder delivered = ServiceOrderTestBuilder.inStatus(ServiceOrderStatus.DELIVERED).build();
			givenTheOrder(delivered);

			assertThatThrownBy(() -> application.deliverVehicle(new DeliverVehicleCommand(delivered.getId(), EMPLOYEE_ID)))
				.isInstanceOf(InvalidServiceOrderTransitionException.class)
				.hasMessage("Não é possível entregar o veículo: a OS está com status \"Entregue\". "
						+ "O veículo já foi entregue.");
			verify(serviceOrderService, never()).save(any());
		}

	}

	@Nested
	class SearchServiceOrders {

		private final Pagination firstPage = new Pagination(0, 20);
		private final Page<ServiceOrderSummary> onePage = new Page<>(
				List.of(new ServiceOrderSummary(UUID.randomUUID(), ServiceOrderStatus.RECEIVED, CUSTOMER_ID,
						"Maria Silva", VEHICLE_ID, PLATE, null, NOW, null)),
				firstPage, 1);

		@Test
		void shouldListTheQueueOfReceivedOrdersForTheMechanic() {
			when(serviceOrderService.search(Set.of(ServiceOrderStatus.RECEIVED), null, null, firstPage))
				.thenReturn(onePage);

			Page<ServiceOrderSummary> page = application
				.searchServiceOrders(new SearchServiceOrdersCommand(Set.of("RECEIVED"), null, null, firstPage));

			assertThat(page).isEqualTo(onePage);
			verifyNoInteractions(customerService, vehicleService);
		}

		@Test
		void shouldListEveryStatusWhenNoStatusIsGiven() {
			when(serviceOrderService.search(Set.of(), null, null, firstPage)).thenReturn(onePage);

			assertThat(application.searchServiceOrders(new SearchServiceOrdersCommand(null, null, null, firstPage)))
				.isEqualTo(onePage);
		}

		@Test
		void shouldCombineSeveralStatusesTheCustomerAndTheVehicle() {
			when(customerService.findCustomer(CUSTOMER_ID)).thenReturn(Optional.of(new Customer(CUSTOMER_ID,
					"Maria Silva", DOCUMENT, Email.of("maria@exemplo.com"), PhoneNumber.of("11987654321"), 0L)));
			when(vehicleService.findVehicle(VEHICLE_ID)).thenReturn(Optional
				.of(new Vehicle(VEHICLE_ID, CUSTOMER_ID, PLATE, "Fiat", "Argo", ModelYear.of(2022), 0L)));
			when(serviceOrderService.search(Set.of(ServiceOrderStatus.IN_DIAGNOSIS, ServiceOrderStatus.AWAITING_APPROVAL),
					CUSTOMER_ID, VEHICLE_ID, firstPage))
				.thenReturn(onePage);

			assertThat(application.searchServiceOrders(new SearchServiceOrdersCommand(
					Set.of("IN_DIAGNOSIS", "AWAITING_APPROVAL"), CUSTOMER_ID, VEHICLE_ID, firstPage)))
				.isEqualTo(onePage);
		}

		@Test
		void shouldNotSearchByAnUnknownStatus() {
			assertThatThrownBy(() -> application
				.searchServiceOrders(new SearchServiceOrdersCommand(Set.of("CANCELLED"), null, null, firstPage)))
				.isInstanceOf(DomainException.class)
				.hasMessage("Status da OS desconhecido: CANCELLED.");
			verifyNoInteractions(serviceOrderService);
		}

		@Test
		void shouldNotSearchByACustomerThatDoesNotExist() {
			when(customerService.findCustomer(CUSTOMER_ID)).thenReturn(Optional.empty());

			assertThatThrownBy(() -> application
				.searchServiceOrders(new SearchServiceOrdersCommand(null, CUSTOMER_ID, null, firstPage)))
				.isInstanceOf(NotFoundException.class)
				.hasMessage("Cliente não encontrado.");
			verifyNoInteractions(serviceOrderService);
		}

		@Test
		void shouldNotSearchByAVehicleThatDoesNotExist() {
			when(vehicleService.findVehicle(VEHICLE_ID)).thenReturn(Optional.empty());

			assertThatThrownBy(() -> application
				.searchServiceOrders(new SearchServiceOrdersCommand(null, null, VEHICLE_ID, firstPage)))
				.isInstanceOf(NotFoundException.class)
				.hasMessage("Veículo não encontrado.");
			verifyNoInteractions(serviceOrderService);
		}

	}

	@Nested
	class ViewServiceOrderDetails {

		@Test
		void shouldShowTheWholeOrder() {
			ServiceOrder delivered = ServiceOrderTestBuilder.inStatus(ServiceOrderStatus.DELIVERED).build();
			when(serviceOrderService.findServiceOrder(delivered.getId())).thenReturn(Optional.of(delivered));

			assertThat(application.viewServiceOrderDetails(new ViewServiceOrderDetailsCommand(delivered.getId())))
				.isSameAs(delivered);
		}

		@Test
		void shouldNotShowAnOrderThatDoesNotExist() {
			UUID orderId = UUID.randomUUID();
			when(serviceOrderService.findServiceOrder(orderId)).thenReturn(Optional.empty());

			assertThatThrownBy(() -> application.viewServiceOrderDetails(new ViewServiceOrderDetailsCommand(orderId)))
				.isInstanceOf(NotFoundException.class)
				.hasMessage("Ordem de serviço não encontrada.");
		}

	}

	/** "Consulta pelo status da OS realizada na API" pelo cliente (ADR-0007, issue #37). */
	@Nested
	class CheckServiceOrderStatus {

		private static final String SAME_NOT_FOUND_MESSAGE = "Não encontramos um veículo com esta placa para este "
				+ "documento. Confira os dados informados.";

		private final CheckServiceOrderStatusCommand command = new CheckServiceOrderStatusCommand(DOCUMENT, PLATE);

		@Test
		void shouldShowTheOrdersOfTheCustomerVehicle() {
			givenCustomerIsRegistered();
			givenVehicleIsRegisteredFor(CUSTOMER_ID);
			List<ServiceOrder> orders = List.of(ServiceOrderTestBuilder.inStatus(ServiceOrderStatus.IN_PROGRESS).build(),
					ServiceOrderTestBuilder.inStatus(ServiceOrderStatus.DELIVERED).build());
			when(serviceOrderService.findServiceOrdersOfCustomerVehicle(CUSTOMER_ID, VEHICLE_ID)).thenReturn(orders);

			assertThat(application.checkServiceOrderStatus(command)).isEqualTo(orders);
		}

		@Test
		void shouldShowNoOrderWhenTheCustomerVehicleHasNone() {
			givenCustomerIsRegistered();
			givenVehicleIsRegisteredFor(CUSTOMER_ID);
			when(serviceOrderService.findServiceOrdersOfCustomerVehicle(CUSTOMER_ID, VEHICLE_ID)).thenReturn(List.of());

			assertThat(application.checkServiceOrderStatus(command)).isEmpty();
		}

		@Test
		void shouldNotRevealTheOrdersWhenTheDocumentIsNotRegistered() {
			when(customerService.findCustomerIdByDocument(DOCUMENT)).thenReturn(Optional.empty());

			assertThatThrownBy(() -> application.checkServiceOrderStatus(command))
				.isInstanceOf(NotFoundException.class)
				.hasMessage(SAME_NOT_FOUND_MESSAGE);
			verify(serviceOrderService, never()).findServiceOrdersOfCustomerVehicle(any(), any());
		}

		@Test
		void shouldNotRevealTheOrdersWhenThePlateIsNotRegistered() {
			givenCustomerIsRegistered();
			when(vehicleService.findVehicleIdByLicensePlate(PLATE)).thenReturn(Optional.empty());

			assertThatThrownBy(() -> application.checkServiceOrderStatus(command))
				.isInstanceOf(NotFoundException.class)
				.hasMessage(SAME_NOT_FOUND_MESSAGE);
			verify(serviceOrderService, never()).findServiceOrdersOfCustomerVehicle(any(), any());
		}

		@Test
		void shouldNotRevealTheOrdersWhenTheVehicleIsDeletedAfterThePlateSearch() {
			givenCustomerIsRegistered();
			when(vehicleService.findVehicleIdByLicensePlate(PLATE)).thenReturn(Optional.of(VEHICLE_ID));
			when(vehicleService.findVehicle(VEHICLE_ID)).thenReturn(Optional.empty());

			assertThatThrownBy(() -> application.checkServiceOrderStatus(command))
				.isInstanceOf(NotFoundException.class)
				.hasMessage(SAME_NOT_FOUND_MESSAGE);
		}

		@Test
		void shouldNotRevealTheOrdersWhenThePlateBelongsToAnotherCustomer() {
			givenCustomerIsRegistered();
			givenVehicleIsRegisteredFor(UUID.randomUUID());

			assertThatThrownBy(() -> application.checkServiceOrderStatus(command))
				.isInstanceOf(NotFoundException.class)
				.hasMessage(SAME_NOT_FOUND_MESSAGE);
			verify(serviceOrderService, never()).findServiceOrdersOfCustomerVehicle(any(), any());
		}

	}

	/**
	 * O histórico da OS ganhou só uma transição, no fim, a partir do status anterior, com a
	 * data e o funcionário informados (issue #35); as transições anteriores ficaram iguais.
	 */
	private static void assertTransitionAdded(ServiceOrder before, ServiceOrder after, ServiceOrderStatus toStatus,
			Instant changedAt, UUID changedBy) {
		List<ServiceOrderStatusChange> history = after.getStatusHistory();
		assertThat(history).hasSize(before.getStatusHistory().size() + 1);
		assertThat(history.subList(0, history.size() - 1)).isEqualTo(before.getStatusHistory());
		assertThat(history.getLast()).satisfies(change -> {
			assertThat(change.getFromStatus()).isEqualTo(before.getStatus());
			assertThat(change.getToStatus()).isEqualTo(toStatus);
			assertThat(change.getChangedAt()).isEqualTo(changedAt);
			assertThat(change.getChangedBy()).isEqualTo(changedBy);
		});
	}

	/**
	 * A ação foi recusada como transição inválida: a exceção traz o status atual e a ação
	 * tentada, e a mensagem cita o status e termina com a dica.
	 */
	private static void assertInvalidTransition(ThrowingCallable action, ServiceOrderStatus currentStatus,
			ServiceOrderAction attemptedAction, String hint) {
		assertThatThrownBy(action).isInstanceOfSatisfying(InvalidServiceOrderTransitionException.class, ex -> {
			assertThat(ex.getCurrentStatus()).isEqualTo(currentStatus);
			assertThat(ex.getAttemptedAction()).isEqualTo(attemptedAction);
			assertThat(ex).hasMessageStartingWith("Não é possível " + attemptedAction.getDescription())
				.hasMessageContaining("\"" + currentStatus.getDescription() + "\"")
				.hasMessageEndingWith(hint);
		});
	}

}
