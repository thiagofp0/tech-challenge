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

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import com.techchallenge.autorepair.core.domain.base.query.pagination.Page;
import com.techchallenge.autorepair.core.domain.base.query.pagination.Pagination;
import com.techchallenge.autorepair.core.domain.commands.serviceorder.CheckServiceOrderStatusCommand;
import com.techchallenge.autorepair.core.domain.commands.serviceorder.DeliverVehicleCommand;
import com.techchallenge.autorepair.core.domain.commands.serviceorder.OpenServiceOrderCommand;
import com.techchallenge.autorepair.core.domain.commands.serviceorder.SearchServiceOrdersCommand;
import com.techchallenge.autorepair.core.domain.commands.serviceorder.ViewServiceOrderDetailsCommand;
import com.techchallenge.autorepair.core.domain.entities.Customer;
import com.techchallenge.autorepair.core.domain.entities.ServiceOrder;
import com.techchallenge.autorepair.core.domain.entities.ServiceOrderTestBuilder;
import com.techchallenge.autorepair.core.domain.entities.Vehicle;
import com.techchallenge.autorepair.core.domain.enums.DocumentType;
import com.techchallenge.autorepair.core.domain.enums.QuoteStatus;
import com.techchallenge.autorepair.core.domain.enums.ServiceOrderAction;
import com.techchallenge.autorepair.core.domain.enums.ServiceOrderStatus;
import com.techchallenge.autorepair.core.domain.events.ServiceOrderOpened;
import com.techchallenge.autorepair.core.domain.events.ServiceOrderStatusChanged;
import com.techchallenge.autorepair.core.domain.events.VehicleDelivered;
import com.techchallenge.autorepair.core.domain.exceptions.DomainException;
import com.techchallenge.autorepair.core.domain.exceptions.InvalidServiceOrderTransitionException;
import com.techchallenge.autorepair.core.domain.exceptions.NotFoundException;
import com.techchallenge.autorepair.core.domain.results.ServiceOrderSummaryResult;
import com.techchallenge.autorepair.core.domain.valueobjects.CustomerDocument;
import com.techchallenge.autorepair.core.domain.valueobjects.Email;
import com.techchallenge.autorepair.core.domain.valueobjects.LicensePlate;
import com.techchallenge.autorepair.core.domain.valueobjects.ModelYear;
import com.techchallenge.autorepair.core.domain.valueobjects.PhoneNumber;
import com.techchallenge.autorepair.core.services.CustomerService;
import com.techchallenge.autorepair.core.services.DomainEventService;
import com.techchallenge.autorepair.core.services.ServiceOrderService;
import com.techchallenge.autorepair.core.services.VehicleService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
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
	private DomainEventService domainEventService;

	private ServiceOrderApplication application;

	@BeforeEach
	void setUp() {
		application = new ServiceOrderApplication(serviceOrderService, customerService, vehicleService,
				domainEventService, Clock.fixed(NOW, ZoneOffset.UTC));
	}

	private static OpenServiceOrderCommand openCommand() {
		return new OpenServiceOrderCommand(DOCUMENT, PLATE, "Barulho ao frear", EMPLOYEE_ID);
	}

	private void givenCustomerIsRegistered() {
		when(customerService.findCustomerIdByDocument(DOCUMENT)).thenReturn(Optional.of(CUSTOMER_ID));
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
			assertThat(publishedEvents(domainEventService)).containsExactly(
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

	/** Depois de todos os marcos do {@link ServiceOrderTestBuilder}, para a execução e a entrega. */
	private static final Instant LATER = ServiceOrderTestBuilder.at(10);

	/** Os casos de uso com o relógio em {@link #LATER}. */
	private void givenTheClockIsAfterEveryMilestone() {
		application = new ServiceOrderApplication(serviceOrderService, customerService, vehicleService,
				domainEventService, Clock.fixed(LATER, ZoneOffset.UTC));
	}

	private void givenTheOrder(ServiceOrder order) {
		when(serviceOrderService.findServiceOrder(order.getId())).thenReturn(Optional.of(order));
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
			assertThat(publishedEvents(domainEventService))
				.containsExactly(new VehicleDelivered(order.getId(), EMPLOYEE_ID, LATER),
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
		private final Page<ServiceOrderSummaryResult> onePage = new Page<>(
				List.of(new ServiceOrderSummaryResult(UUID.randomUUID(), ServiceOrderStatus.RECEIVED, CUSTOMER_ID,
						"Maria Silva", VEHICLE_ID, PLATE, null, NOW, null)),
				firstPage, 1);

		@Test
		void shouldListTheQueueOfReceivedOrdersForTheMechanic() {
			when(serviceOrderService.search(Set.of(ServiceOrderStatus.RECEIVED), null, null, firstPage))
				.thenReturn(onePage);

			Page<ServiceOrderSummaryResult> page = application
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

}
