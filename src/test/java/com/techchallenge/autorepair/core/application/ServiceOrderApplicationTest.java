package com.techchallenge.autorepair.core.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;

import com.techchallenge.autorepair.core.domain.commands.serviceorder.OpenServiceOrderCommand;
import com.techchallenge.autorepair.core.domain.entities.ServiceOrder;
import com.techchallenge.autorepair.core.domain.entities.Vehicle;
import com.techchallenge.autorepair.core.domain.enums.DocumentType;
import com.techchallenge.autorepair.core.domain.enums.ServiceOrderStatus;
import com.techchallenge.autorepair.core.domain.exceptions.DomainException;
import com.techchallenge.autorepair.core.domain.exceptions.NotFoundException;
import com.techchallenge.autorepair.core.domain.valueobjects.CustomerDocument;
import com.techchallenge.autorepair.core.domain.valueobjects.LicensePlate;
import com.techchallenge.autorepair.core.domain.valueobjects.ModelYear;
import com.techchallenge.autorepair.core.services.CustomerService;
import com.techchallenge.autorepair.core.services.ServiceOrderService;
import com.techchallenge.autorepair.core.services.VehicleService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class ServiceOrderApplicationTest {

	private static final Instant NOW = Instant.parse("2026-12-19T13:00:00Z");
	private static final UUID CUSTOMER_ID = UUID.randomUUID();
	private static final UUID VEHICLE_ID = UUID.randomUUID();
	private static final CustomerDocument DOCUMENT = CustomerDocument.of(DocumentType.CPF, "52998224725");
	private static final LicensePlate PLATE = LicensePlate.of("ABC1D23");

	@Mock
	private ServiceOrderService serviceOrderService;

	@Mock
	private CustomerService customerService;

	@Mock
	private VehicleService vehicleService;

	private ServiceOrderApplication application;

	@BeforeEach
	void setUp() {
		application = new ServiceOrderApplication(serviceOrderService, customerService, vehicleService,
				Clock.fixed(NOW, ZoneOffset.UTC));
	}

	private static OpenServiceOrderCommand openCommand() {
		return new OpenServiceOrderCommand(DOCUMENT, PLATE, "Barulho ao frear");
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
			verify(serviceOrderService).save(order);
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

}
