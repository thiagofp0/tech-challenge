package com.techchallenge.autorepair.core.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import com.techchallenge.autorepair.core.domain.entities.Customer;
import com.techchallenge.autorepair.core.domain.entities.ServiceOrder;
import com.techchallenge.autorepair.core.domain.entities.ServiceOrderTestBuilder;
import com.techchallenge.autorepair.core.domain.entities.Vehicle;
import com.techchallenge.autorepair.core.domain.enums.DocumentType;
import com.techchallenge.autorepair.core.domain.enums.QuoteStatus;
import com.techchallenge.autorepair.core.domain.enums.ServiceOrderStatus;
import com.techchallenge.autorepair.core.domain.events.QuoteGenerated;
import com.techchallenge.autorepair.core.domain.events.ServiceOrderStatusChanged;
import com.techchallenge.autorepair.core.domain.exceptions.NotFoundException;
import com.techchallenge.autorepair.core.domain.valueobjects.CustomerDocument;
import com.techchallenge.autorepair.core.domain.valueobjects.Email;
import com.techchallenge.autorepair.core.domain.valueobjects.LicensePlate;
import com.techchallenge.autorepair.core.domain.valueobjects.ModelYear;
import com.techchallenge.autorepair.core.domain.valueobjects.Money;
import com.techchallenge.autorepair.core.domain.valueobjects.PhoneNumber;
import com.techchallenge.autorepair.core.services.CustomerNotificationService;
import com.techchallenge.autorepair.core.services.CustomerService;
import com.techchallenge.autorepair.core.services.ServiceOrderService;
import com.techchallenge.autorepair.core.services.VehicleService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class CustomerNotificationApplicationTest {

	private static final Instant NOW = Instant.parse("2026-12-19T13:00:00Z");
	private static final UUID CUSTOMER_ID = UUID.randomUUID();
	private static final UUID VEHICLE_ID = UUID.randomUUID();

	@Mock
	private ServiceOrderService serviceOrderService;

	@Mock
	private CustomerService customerService;

	@Mock
	private VehicleService vehicleService;

	@Mock
	private CustomerNotificationService customerNotificationService;

	private CustomerNotificationApplication application;

	private final Customer customer = new Customer(CUSTOMER_ID, "Maria Silva",
			CustomerDocument.of(DocumentType.CPF, "52998224725"), Email.of("maria@exemplo.com"),
			PhoneNumber.of("11987654321"), 0L);

	private final Vehicle vehicle = new Vehicle(VEHICLE_ID, CUSTOMER_ID, LicensePlate.of("ABC1D23"), "Fiat", "Argo",
			ModelYear.of(2022), 0L);

	@BeforeEach
	void setUp() {
		application = new CustomerNotificationApplication(serviceOrderService, customerService, vehicleService,
				customerNotificationService);
	}

	private ServiceOrder givenTheSavedOrder(ServiceOrderTestBuilder builder) {
		ServiceOrder order = builder.customerId(CUSTOMER_ID).vehicleId(VEHICLE_ID).build();
		when(serviceOrderService.findServiceOrder(order.getId())).thenReturn(Optional.of(order));
		return order;
	}

	private void givenTheCustomerAndTheVehicle() {
		when(customerService.findCustomer(CUSTOMER_ID)).thenReturn(Optional.of(customer));
		when(vehicleService.findVehicle(VEHICLE_ID)).thenReturn(Optional.of(vehicle));
	}

	private static ServiceOrderStatusChanged changedTo(ServiceOrder order, ServiceOrderStatus from,
			ServiceOrderStatus to) {
		return new ServiceOrderStatusChanged(order.getId(), from, to, null, NOW);
	}

	@Nested
	class WhenTheQuoteIsGenerated {

		private QuoteGenerated quoteGenerated(ServiceOrder order) {
			return new QuoteGenerated(order.getId(), Money.of(new BigDecimal("484.75")), NOW);
		}

		@Test
		void shouldSendTheSavedQuoteToTheCustomerAskingForApproval() {
			ServiceOrder order = givenTheSavedOrder(ServiceOrderTestBuilder.inStatus(ServiceOrderStatus.AWAITING_APPROVAL));
			givenTheCustomerAndTheVehicle();
			when(customerNotificationService.sendQuoteForApproval(customer, vehicle, order)).thenReturn(true);

			assertThat(application.sendQuoteForApproval(quoteGenerated(order))).isTrue();
			verify(customerNotificationService).sendQuoteForApproval(customer, vehicle, order);
		}

		@Test
		void shouldTellThatTheEmailWasNotSent() {
			ServiceOrder order = givenTheSavedOrder(ServiceOrderTestBuilder.inStatus(ServiceOrderStatus.AWAITING_APPROVAL));
			givenTheCustomerAndTheVehicle();
			when(customerNotificationService.sendQuoteForApproval(customer, vehicle, order)).thenReturn(false);

			assertThat(application.sendQuoteForApproval(quoteGenerated(order))).isFalse();
		}

		@Test
		void shouldNotSendTheQuoteWhenTheOrderIsNotFound() {
			ServiceOrder order = ServiceOrderTestBuilder.inStatus(ServiceOrderStatus.AWAITING_APPROVAL).build();
			when(serviceOrderService.findServiceOrder(order.getId())).thenReturn(Optional.empty());

			assertThatThrownBy(() -> application.sendQuoteForApproval(quoteGenerated(order)))
				.isInstanceOf(NotFoundException.class)
				.hasMessage("Ordem de serviço não encontrada.");
			verifyNoInteractions(customerService, vehicleService, customerNotificationService);
		}

		@Test
		void shouldNotSendTheQuoteWhenTheCustomerIsNotFound() {
			ServiceOrder order = givenTheSavedOrder(ServiceOrderTestBuilder.inStatus(ServiceOrderStatus.AWAITING_APPROVAL));
			when(customerService.findCustomer(CUSTOMER_ID)).thenReturn(Optional.empty());

			assertThatThrownBy(() -> application.sendQuoteForApproval(quoteGenerated(order)))
				.isInstanceOf(NotFoundException.class)
				.hasMessage("Cliente da OS não encontrado.");
			verifyNoInteractions(customerNotificationService);
		}

		@Test
		void shouldNotSendTheQuoteWhenTheVehicleIsNotFound() {
			ServiceOrder order = givenTheSavedOrder(ServiceOrderTestBuilder.inStatus(ServiceOrderStatus.AWAITING_APPROVAL));
			when(customerService.findCustomer(CUSTOMER_ID)).thenReturn(Optional.of(customer));
			when(vehicleService.findVehicle(VEHICLE_ID)).thenReturn(Optional.empty());

			assertThatThrownBy(() -> application.sendQuoteForApproval(quoteGenerated(order)))
				.isInstanceOf(NotFoundException.class)
				.hasMessage("Veículo da OS não encontrado.");
			verifyNoInteractions(customerNotificationService);
		}

	}

	@Nested
	class WhenTheStatusChanges {

		@Test
		void shouldTellTheCustomerThatTheOrderIsFinished() {
			ServiceOrder order = givenTheSavedOrder(
					ServiceOrderTestBuilder.inStatus(ServiceOrderStatus.FINISHED, QuoteStatus.APPROVED));
			givenTheCustomerAndTheVehicle();
			when(customerNotificationService.notifyServiceOrderFinished(customer, vehicle, order)).thenReturn(true);

			assertThat(application.notifyServiceOrderFinished(
					changedTo(order, ServiceOrderStatus.IN_PROGRESS, ServiceOrderStatus.FINISHED)))
				.isTrue();
			verify(customerNotificationService).notifyServiceOrderFinished(customer, vehicle, order);
		}

		@Test
		void shouldTellThatTheFinishedOrderEmailWasNotSent() {
			ServiceOrder order = givenTheSavedOrder(
					ServiceOrderTestBuilder.inStatus(ServiceOrderStatus.FINISHED, QuoteStatus.REJECTED));
			givenTheCustomerAndTheVehicle();
			when(customerNotificationService.notifyServiceOrderFinished(customer, vehicle, order)).thenReturn(false);

			assertThat(application.notifyServiceOrderFinished(
					changedTo(order, ServiceOrderStatus.AWAITING_APPROVAL, ServiceOrderStatus.FINISHED)))
				.isFalse();
		}

		@ParameterizedTest
		@EnumSource(value = ServiceOrderStatus.class, names = "FINISHED", mode = EnumSource.Mode.EXCLUDE)
		void shouldNotNotifyTheCustomerOfTheOtherStatuses(ServiceOrderStatus status) {
			ServiceOrder order = ServiceOrderTestBuilder.inStatus(ServiceOrderStatus.RECEIVED).build();

			assertThat(application.notifyServiceOrderFinished(changedTo(order, null, status))).isTrue();
			verifyNoInteractions(serviceOrderService, customerService, vehicleService, customerNotificationService);
		}

	}

}
