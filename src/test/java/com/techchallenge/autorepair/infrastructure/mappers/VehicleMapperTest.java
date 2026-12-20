package com.techchallenge.autorepair.infrastructure.mappers;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.UUID;

import com.techchallenge.autorepair.core.domain.base.query.pagination.Pagination;
import com.techchallenge.autorepair.core.domain.commands.vehicle.ChangeVehicleDetailsCommand;
import com.techchallenge.autorepair.core.domain.commands.vehicle.RegisterVehicleCommand;
import com.techchallenge.autorepair.core.domain.commands.vehicle.SearchVehiclesCommand;
import com.techchallenge.autorepair.core.domain.commands.vehicle.TransferVehicleCommand;
import com.techchallenge.autorepair.core.domain.entities.Vehicle;
import com.techchallenge.autorepair.core.domain.exceptions.DomainException;
import com.techchallenge.autorepair.core.domain.valueobjects.LicensePlate;
import com.techchallenge.autorepair.core.domain.valueobjects.ModelYear;
import com.techchallenge.autorepair.infrastructure.dto.api.requestmodel.RegisterVehicleRequestModel;
import com.techchallenge.autorepair.infrastructure.dto.api.requestmodel.TransferVehicleRequestModel;
import com.techchallenge.autorepair.infrastructure.dto.api.requestmodel.VehicleDetailsRequestModel;
import com.techchallenge.autorepair.infrastructure.dto.api.responsemodel.VehicleResponseModel;
import com.techchallenge.autorepair.infrastructure.dto.database.VehicleDbModel;
import org.junit.jupiter.api.Test;

class VehicleMapperTest {

	private static final UUID ID = UUID.randomUUID();
	private static final UUID CUSTOMER_ID = UUID.randomUUID();
	private static final LicensePlate PLATE = LicensePlate.of("ABC1D23");

	@Test
	void shouldMapTheRegistrationToTheCommand() {
		RegisterVehicleCommand command = VehicleMapper
			.toRegisterCommand(new RegisterVehicleRequestModel(CUSTOMER_ID, "abc-1d23", " Fiat ", " Argo ", 2022));

		assertThat(command.customerId()).isEqualTo(CUSTOMER_ID);
		assertThat(command.licensePlate()).isEqualTo(PLATE);
		assertThat(command.brand()).isEqualTo("Fiat");
		assertThat(command.model()).isEqualTo("Argo");
		assertThat(command.modelYear()).isEqualTo(ModelYear.of(2022));
	}

	@Test
	void shouldMapTheDetailsToTheChangeCommand() {
		ChangeVehicleDetailsCommand command = VehicleMapper
			.toChangeDetailsCommand(ID, new VehicleDetailsRequestModel("ABC1D23", "Fiat", "Argo", 2023));

		assertThat(command.vehicleId()).isEqualTo(ID);
		assertThat(command.licensePlate()).isEqualTo(PLATE);
		assertThat(command.modelYear()).isEqualTo(ModelYear.of(2023));
	}

	@Test
	void shouldValidateThePlateAndTheYearOfTheRequest() {
		assertThatThrownBy(() -> VehicleMapper
			.toRegisterCommand(new RegisterVehicleRequestModel(CUSTOMER_ID, "AB12345", "Fiat", "Argo", 2022)))
			.isInstanceOf(DomainException.class)
			.hasMessage("Placa inválida: use o padrão ABC1234 ou o Mercosul ABC1D23.");
		assertThatThrownBy(() -> VehicleMapper
			.toChangeDetailsCommand(ID, new VehicleDetailsRequestModel("ABC1D23", "Fiat", "Argo", 1899)))
			.isInstanceOf(DomainException.class)
			.hasMessageStartingWith("Ano do modelo inválido");
	}

	@Test
	void shouldMapTheTransferToTheCommand() {
		TransferVehicleCommand command = VehicleMapper.toTransferCommand(ID, new TransferVehicleRequestModel(CUSTOMER_ID));

		assertThat(command.vehicleId()).isEqualTo(ID);
		assertThat(command.newCustomerId()).isEqualTo(CUSTOMER_ID);
	}

	@Test
	void shouldMapTheIdToTheViewAndDeleteCommands() {
		assertThat(VehicleMapper.toViewDetailsCommand(ID).vehicleId()).isEqualTo(ID);
		assertThat(VehicleMapper.toDeleteCommand(ID).vehicleId()).isEqualTo(ID);
	}

	@Test
	void shouldTreatABlankPlateAsNoFilter() {
		SearchVehiclesCommand command = VehicleMapper.toSearchCommand(CUSTOMER_ID, " ", 2, 5);

		assertThat(command.customerId()).isEqualTo(CUSTOMER_ID);
		assertThat(command.licensePlate()).isNull();
		assertThat(command.pagination()).isEqualTo(new Pagination(2, 5));
		assertThat(VehicleMapper.toSearchCommand(null, null, 0, 20).licensePlate()).isNull();
	}

	@Test
	void shouldValidateThePlateOfTheSearch() {
		assertThat(VehicleMapper.toSearchCommand(null, "abc-1d23", 0, 20).licensePlate()).isEqualTo(PLATE);
		assertThatThrownBy(() -> VehicleMapper.toSearchCommand(null, "123", 0, 20))
			.isInstanceOf(DomainException.class)
			.hasMessage("Placa inválida: use o padrão ABC1234 ou o Mercosul ABC1D23.");
	}

	@Test
	void shouldMapTheVehicleToTheResponse() {
		Vehicle vehicle = new Vehicle(ID, CUSTOMER_ID, PLATE, "Fiat", "Argo", ModelYear.of(2022), 1L);

		assertThat(VehicleMapper.toResponse(vehicle))
			.isEqualTo(new VehicleResponseModel(ID, CUSTOMER_ID, "ABC1D23", "Fiat", "Argo", 2022));
	}

	@Test
	void shouldMapTheRowToTheVehicle() {
		Vehicle vehicle = VehicleMapper
			.toDomain(new VehicleDbModel(ID, CUSTOMER_ID, "ABC1D23", "Fiat", "Argo", 2022, 7L));

		assertThat(vehicle.getId()).isEqualTo(ID);
		assertThat(vehicle.getCustomerId()).isEqualTo(CUSTOMER_ID);
		assertThat(vehicle.getLicensePlate()).isEqualTo(PLATE);
		assertThat(vehicle.getBrand()).isEqualTo("Fiat");
		assertThat(vehicle.getModel()).isEqualTo("Argo");
		assertThat(vehicle.getModelYear()).isEqualTo(ModelYear.of(2022));
		assertThat(vehicle.getVersion()).isEqualTo(7L);
	}

}
