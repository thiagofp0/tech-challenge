package com.techchallenge.autorepair.core.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;

import com.techchallenge.autorepair.core.domain.commands.serviceorder.AddRequestedRepairJobCommand;
import com.techchallenge.autorepair.core.domain.commands.serviceorder.AddUnrequestedRepairJobCommand;
import com.techchallenge.autorepair.core.domain.commands.serviceorder.OpenServiceOrderCommand;
import com.techchallenge.autorepair.core.domain.entities.RepairJob;
import com.techchallenge.autorepair.core.domain.entities.ServiceOrder;
import com.techchallenge.autorepair.core.domain.entities.ServiceOrderRepairJob;
import com.techchallenge.autorepair.core.domain.entities.ServiceOrderTestBuilder;
import com.techchallenge.autorepair.core.domain.entities.Vehicle;
import com.techchallenge.autorepair.core.domain.enums.DocumentType;
import com.techchallenge.autorepair.core.domain.enums.ServiceOrderStatus;
import com.techchallenge.autorepair.core.domain.exceptions.DomainException;
import com.techchallenge.autorepair.core.domain.exceptions.NotFoundException;
import com.techchallenge.autorepair.core.domain.valueobjects.CustomerDocument;
import com.techchallenge.autorepair.core.domain.valueobjects.LicensePlate;
import com.techchallenge.autorepair.core.domain.valueobjects.ModelYear;
import com.techchallenge.autorepair.core.domain.valueobjects.Money;
import com.techchallenge.autorepair.core.services.CustomerService;
import com.techchallenge.autorepair.core.services.RepairJobService;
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

	private ServiceOrderApplication application;

	@BeforeEach
	void setUp() {
		application = new ServiceOrderApplication(serviceOrderService, customerService, vehicleService,
				repairJobService, Clock.fixed(NOW, ZoneOffset.UTC));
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
			verify(serviceOrderService).save(order);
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

			assertThatThrownBy(() -> application.addRequestedRepairJob(requested(order, oilChange.getId(), 1)))
				.isInstanceOf(DomainException.class)
				.hasMessage("Serviços e peças só podem ser adicionados à OS até o fim do diagnóstico.");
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

}
