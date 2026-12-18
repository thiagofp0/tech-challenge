package com.techchallenge.autorepair.core.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.techchallenge.autorepair.core.domain.base.query.pagination.Page;
import com.techchallenge.autorepair.core.domain.base.query.pagination.Pagination;
import com.techchallenge.autorepair.core.domain.commands.vehicle.ChangeVehicleDetailsCommand;
import com.techchallenge.autorepair.core.domain.commands.vehicle.DeleteVehicleCommand;
import com.techchallenge.autorepair.core.domain.commands.vehicle.RegisterVehicleCommand;
import com.techchallenge.autorepair.core.domain.commands.vehicle.SearchVehiclesCommand;
import com.techchallenge.autorepair.core.domain.commands.vehicle.TransferVehicleCommand;
import com.techchallenge.autorepair.core.domain.commands.vehicle.ViewVehicleDetailsCommand;
import com.techchallenge.autorepair.core.domain.entities.Customer;
import com.techchallenge.autorepair.core.domain.entities.Vehicle;
import com.techchallenge.autorepair.core.domain.enums.DocumentType;
import com.techchallenge.autorepair.core.domain.exceptions.DomainException;
import com.techchallenge.autorepair.core.domain.exceptions.NotFoundException;
import com.techchallenge.autorepair.core.domain.valueobjects.CustomerDocument;
import com.techchallenge.autorepair.core.domain.valueobjects.Email;
import com.techchallenge.autorepair.core.domain.valueobjects.LicensePlate;
import com.techchallenge.autorepair.core.domain.valueobjects.ModelYear;
import com.techchallenge.autorepair.core.domain.valueobjects.PhoneNumber;
import com.techchallenge.autorepair.core.services.CustomerService;
import com.techchallenge.autorepair.core.services.VehicleService;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class VehicleApplicationTest {

	private static final UUID ID = UUID.randomUUID();
	private static final UUID OWNER_ID = UUID.randomUUID();
	private static final UUID NEW_OWNER_ID = UUID.randomUUID();
	private static final LicensePlate PLATE = LicensePlate.of("ABC1234");
	private static final LicensePlate MERCOSUL_PLATE = LicensePlate.of("ABC1C34");
	private static final ModelYear YEAR = ModelYear.of(2022);

	@Mock
	private VehicleService vehicleService;

	@Mock
	private CustomerService customerService;

	@InjectMocks
	private VehicleApplication application;

	private static Vehicle argo() {
		return new Vehicle(ID, OWNER_ID, PLATE, "Fiat", "Argo", YEAR, 3L);
	}

	private void givenCustomerExists(UUID customerId) {
		Customer customer = new Customer(customerId, "Maria Silva",
				CustomerDocument.of(DocumentType.CPF, "52998224725"), Email.of("maria@exemplo.com"),
				PhoneNumber.of("11987654321"), 0L);
		when(customerService.findCustomer(customerId)).thenReturn(Optional.of(customer));
	}

	private void givenSavedAsIs() {
		when(vehicleService.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
	}

	@Nested
	class RegisterVehicle {

		@Test
		void shouldRegisterTheVehicleOfTheCustomer() {
			givenCustomerExists(OWNER_ID);
			when(vehicleService.findVehicleIdByLicensePlate(PLATE)).thenReturn(Optional.empty());
			givenSavedAsIs();

			Vehicle vehicle = application
				.registerVehicle(new RegisterVehicleCommand(OWNER_ID, PLATE, "Fiat", "Argo", YEAR));

			assertThat(vehicle.getId()).isNotNull();
			assertThat(vehicle.getCustomerId()).isEqualTo(OWNER_ID);
			assertThat(vehicle.getLicensePlate()).isEqualTo(PLATE);
			assertThat(vehicle.getBrand()).isEqualTo("Fiat");
			assertThat(vehicle.getModel()).isEqualTo("Argo");
			assertThat(vehicle.getModelYear()).isEqualTo(YEAR);
			assertThat(vehicle.getVersion()).isNull();
		}

		@Test
		void shouldNotRegisterForAnUnknownCustomer() {
			when(customerService.findCustomer(OWNER_ID)).thenReturn(Optional.empty());

			assertThatThrownBy(() -> application
				.registerVehicle(new RegisterVehicleCommand(OWNER_ID, PLATE, "Fiat", "Argo", YEAR)))
				.isInstanceOf(NotFoundException.class)
				.hasMessage("Cliente não encontrado.");
			verify(vehicleService, never()).save(any());
		}

		@Test
		void shouldNotRegisterAPlateThatBelongsToAnotherVehicle() {
			givenCustomerExists(OWNER_ID);
			when(vehicleService.findVehicleIdByLicensePlate(PLATE)).thenReturn(Optional.of(UUID.randomUUID()));

			assertThatThrownBy(() -> application
				.registerVehicle(new RegisterVehicleCommand(OWNER_ID, PLATE, "Fiat", "Argo", YEAR)))
				.isInstanceOf(DomainException.class)
				.hasMessage("Já existe um veículo com esta placa.");
			verify(vehicleService, never()).save(any());
		}

	}

	@Nested
	class ViewVehicleDetails {

		@Test
		void shouldReturnTheVehicle() {
			Vehicle vehicle = argo();
			when(vehicleService.findVehicle(ID)).thenReturn(Optional.of(vehicle));

			assertThat(application.viewVehicleDetails(new ViewVehicleDetailsCommand(ID))).isSameAs(vehicle);
		}

		@Test
		void shouldNotFindAnUnknownVehicle() {
			when(vehicleService.findVehicle(ID)).thenReturn(Optional.empty());

			assertThatThrownBy(() -> application.viewVehicleDetails(new ViewVehicleDetailsCommand(ID)))
				.isInstanceOf(NotFoundException.class)
				.hasMessage("Veículo não encontrado.");
		}

	}

	@Nested
	class SearchVehicles {

		@Test
		void shouldSearchThePlateAmongTheVehiclesOfTheCustomer() {
			Pagination pagination = new Pagination(0, 10);
			Page<Vehicle> page = new Page<>(List.of(argo()), pagination, 1);
			givenCustomerExists(OWNER_ID);
			when(vehicleService.search(OWNER_ID, PLATE, pagination)).thenReturn(page);

			assertThat(application.searchVehicles(new SearchVehiclesCommand(OWNER_ID, PLATE, pagination)))
				.isSameAs(page);
		}

		@Test
		void shouldListAllVehiclesWithoutCheckingACustomer() {
			Pagination pagination = Pagination.firstPage();
			Page<Vehicle> page = new Page<>(List.of(), pagination, 0);
			when(vehicleService.search(null, null, pagination)).thenReturn(page);

			assertThat(application.searchVehicles(new SearchVehiclesCommand(null, null, pagination))).isSameAs(page);
			verifyNoInteractions(customerService);
		}

		@Test
		void shouldNotListTheVehiclesOfAnUnknownCustomer() {
			when(customerService.findCustomer(OWNER_ID)).thenReturn(Optional.empty());

			assertThatThrownBy(() -> application
				.searchVehicles(new SearchVehiclesCommand(OWNER_ID, null, Pagination.firstPage())))
				.isInstanceOf(NotFoundException.class)
				.hasMessage("Cliente não encontrado.");
			verify(vehicleService, never()).search(any(), any(), any());
		}

	}

	@Nested
	class ChangeVehicleDetails {

		@Test
		void shouldChangeTheDetailsKeepingTheOwnerAndTheVersion() {
			when(vehicleService.findVehicle(ID)).thenReturn(Optional.of(argo()));
			when(vehicleService.findVehicleIdByLicensePlate(MERCOSUL_PLATE)).thenReturn(Optional.empty());
			givenSavedAsIs();

			Vehicle changed = application
				.changeVehicleDetails(new ChangeVehicleDetailsCommand(ID, MERCOSUL_PLATE, "Fiat", "Argo Drive",
						ModelYear.of(2023)));

			assertThat(changed.getId()).isEqualTo(ID);
			assertThat(changed.getCustomerId()).isEqualTo(OWNER_ID);
			assertThat(changed.getLicensePlate()).isEqualTo(MERCOSUL_PLATE);
			assertThat(changed.getModel()).isEqualTo("Argo Drive");
			assertThat(changed.getModelYear()).isEqualTo(ModelYear.of(2023));
			assertThat(changed.getVersion()).isEqualTo(3L);
		}

		@Test
		void shouldLetTheVehicleKeepItsOwnPlate() {
			when(vehicleService.findVehicle(ID)).thenReturn(Optional.of(argo()));
			when(vehicleService.findVehicleIdByLicensePlate(PLATE)).thenReturn(Optional.of(ID));
			givenSavedAsIs();

			assertThat(application
				.changeVehicleDetails(new ChangeVehicleDetailsCommand(ID, PLATE, "Fiat", "Argo Trekking", YEAR))
				.getModel()).isEqualTo("Argo Trekking");
		}

		@Test
		void shouldNotChangeThePlateToTheOneOfAnotherVehicle() {
			when(vehicleService.findVehicle(ID)).thenReturn(Optional.of(argo()));
			when(vehicleService.findVehicleIdByLicensePlate(MERCOSUL_PLATE)).thenReturn(Optional.of(UUID.randomUUID()));

			assertThatThrownBy(() -> application
				.changeVehicleDetails(new ChangeVehicleDetailsCommand(ID, MERCOSUL_PLATE, "Fiat", "Argo", YEAR)))
				.isInstanceOf(DomainException.class)
				.hasMessage("Já existe um veículo com esta placa.");
			verify(vehicleService, never()).save(any());
		}

		@Test
		void shouldNotChangeAnUnknownVehicle() {
			when(vehicleService.findVehicle(ID)).thenReturn(Optional.empty());

			assertThatThrownBy(() -> application
				.changeVehicleDetails(new ChangeVehicleDetailsCommand(ID, PLATE, "Fiat", "Argo", YEAR)))
				.isInstanceOf(NotFoundException.class)
				.hasMessage("Veículo não encontrado.");
		}

	}

	@Nested
	class TransferVehicle {

		@Test
		void shouldTransferTheVehicleToTheNewOwner() {
			when(vehicleService.findVehicle(ID)).thenReturn(Optional.of(argo()));
			givenCustomerExists(NEW_OWNER_ID);
			givenSavedAsIs();

			Vehicle transferred = application.transferVehicle(new TransferVehicleCommand(ID, NEW_OWNER_ID));

			assertThat(transferred.getId()).isEqualTo(ID);
			assertThat(transferred.getCustomerId()).isEqualTo(NEW_OWNER_ID);
			assertThat(transferred.getLicensePlate()).isEqualTo(PLATE);
			assertThat(transferred.getBrand()).isEqualTo("Fiat");
			assertThat(transferred.getModel()).isEqualTo("Argo");
			assertThat(transferred.getModelYear()).isEqualTo(YEAR);
			assertThat(transferred.getVersion()).isEqualTo(3L);
		}

		@Test
		void shouldNotTransferToTheCurrentOwner() {
			when(vehicleService.findVehicle(ID)).thenReturn(Optional.of(argo()));

			assertThatThrownBy(() -> application.transferVehicle(new TransferVehicleCommand(ID, OWNER_ID)))
				.isInstanceOf(DomainException.class)
				.hasMessage("O veículo já pertence a este cliente.");
			verify(vehicleService, never()).save(any());
		}

		@Test
		void shouldNotTransferToAnUnknownCustomer() {
			when(vehicleService.findVehicle(ID)).thenReturn(Optional.of(argo()));
			when(customerService.findCustomer(NEW_OWNER_ID)).thenReturn(Optional.empty());

			assertThatThrownBy(() -> application.transferVehicle(new TransferVehicleCommand(ID, NEW_OWNER_ID)))
				.isInstanceOf(NotFoundException.class)
				.hasMessage("Cliente não encontrado.");
			verify(vehicleService, never()).save(any());
		}

		@Test
		void shouldNotTransferAnUnknownVehicle() {
			when(vehicleService.findVehicle(ID)).thenReturn(Optional.empty());

			assertThatThrownBy(() -> application.transferVehicle(new TransferVehicleCommand(ID, NEW_OWNER_ID)))
				.isInstanceOf(NotFoundException.class)
				.hasMessage("Veículo não encontrado.");
		}

	}

	@Nested
	class DeleteVehicle {

		@Test
		void shouldDeleteAVehicleWithoutServiceOrders() {
			Vehicle vehicle = argo();
			when(vehicleService.findVehicle(ID)).thenReturn(Optional.of(vehicle));
			when(vehicleService.hasAnyServiceOrder(ID)).thenReturn(false);

			application.deleteVehicle(new DeleteVehicleCommand(ID));

			verify(vehicleService).delete(vehicle);
		}

		@Test
		void shouldNotDeleteAVehicleWithServiceOrders() {
			when(vehicleService.findVehicle(ID)).thenReturn(Optional.of(argo()));
			when(vehicleService.hasAnyServiceOrder(ID)).thenReturn(true);

			assertThatThrownBy(() -> application.deleteVehicle(new DeleteVehicleCommand(ID)))
				.isInstanceOf(DomainException.class)
				.hasMessage("Não é possível excluir o veículo porque ele tem OS associada.");
			verify(vehicleService, never()).delete(any());
		}

		@Test
		void shouldNotDeleteAnUnknownVehicle() {
			when(vehicleService.findVehicle(ID)).thenReturn(Optional.empty());

			assertThatThrownBy(() -> application.deleteVehicle(new DeleteVehicleCommand(ID)))
				.isInstanceOf(NotFoundException.class)
				.hasMessage("Veículo não encontrado.");
		}

	}

}
