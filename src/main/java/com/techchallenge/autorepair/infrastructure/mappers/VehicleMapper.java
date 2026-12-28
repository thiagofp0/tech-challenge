package com.techchallenge.autorepair.infrastructure.mappers;

import java.util.UUID;

import com.techchallenge.autorepair.core.domain.base.query.pagination.Pagination;
import com.techchallenge.autorepair.core.domain.commands.vehicle.ChangeVehicleDetailsCommand;
import com.techchallenge.autorepair.core.domain.commands.vehicle.DeleteVehicleCommand;
import com.techchallenge.autorepair.core.domain.commands.vehicle.RegisterVehicleCommand;
import com.techchallenge.autorepair.core.domain.commands.vehicle.SearchVehiclesCommand;
import com.techchallenge.autorepair.core.domain.commands.vehicle.TransferVehicleCommand;
import com.techchallenge.autorepair.core.domain.commands.vehicle.ViewVehicleDetailsCommand;
import com.techchallenge.autorepair.core.domain.entities.Vehicle;
import com.techchallenge.autorepair.core.domain.valueobjects.LicensePlate;
import com.techchallenge.autorepair.core.domain.valueobjects.ModelYear;
import com.techchallenge.autorepair.infrastructure.dto.api.requestmodel.RegisterVehicleRequestModel;
import com.techchallenge.autorepair.infrastructure.dto.api.requestmodel.TransferVehicleRequestModel;
import com.techchallenge.autorepair.infrastructure.dto.api.requestmodel.VehicleDetailsRequestModel;
import com.techchallenge.autorepair.infrastructure.dto.api.responsemodel.VehicleResponseModel;
import com.techchallenge.autorepair.infrastructure.dto.database.VehicleDbModel;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;

/**
 * Conversões do veículo: o corpo e os parâmetros das requisições viram os comandos do
 * core (ADR-0017), com a placa e o ano do modelo já como value objects, que se validam ao
 * serem criados; o {@link Vehicle} vira o corpo da resposta, e a linha de
 * {@code vehicle} vira o {@link Vehicle}.
 */
@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class VehicleMapper {

	public static RegisterVehicleCommand toRegisterCommand(RegisterVehicleRequestModel request) {
		return new RegisterVehicleCommand(request.customerId(), LicensePlate.of(request.licensePlate()),
				request.brand(), request.model(), ModelYear.of(request.modelYear()));
	}

	public static ChangeVehicleDetailsCommand toChangeDetailsCommand(UUID id, VehicleDetailsRequestModel request) {
		return new ChangeVehicleDetailsCommand(id, LicensePlate.of(request.licensePlate()), request.brand(),
				request.model(), ModelYear.of(request.modelYear()));
	}

	public static TransferVehicleCommand toTransferCommand(UUID id, TransferVehicleRequestModel request) {
		return new TransferVehicleCommand(id, request.customerId());
	}

	public static ViewVehicleDetailsCommand toViewDetailsCommand(UUID id) {
		return new ViewVehicleDetailsCommand(id);
	}

	public static DeleteVehicleCommand toDeleteCommand(UUID id) {
		return new DeleteVehicleCommand(id);
	}

	/** Placa em branco é ausência de filtro; preenchida, é validada como no cadastro. */
	public static SearchVehiclesCommand toSearchCommand(UUID customerId, String licensePlate, int page, int size) {
		LicensePlate plate = licensePlate == null || licensePlate.isBlank() ? null : LicensePlate.of(licensePlate);
		return new SearchVehiclesCommand(customerId, plate, new Pagination(page, size));
	}

	public static VehicleResponseModel toResponse(Vehicle vehicle) {
		return new VehicleResponseModel(vehicle.getId(), vehicle.getCustomerId(), vehicle.getLicensePlate().value(),
				vehicle.getBrand(), vehicle.getModel(), vehicle.getModelYear().value());
	}

	public static Vehicle toDomain(VehicleDbModel row) {
		return new Vehicle(row.id(), row.customerId(), LicensePlate.of(row.licensePlate()), row.brand(), row.model(),
				new ModelYear(row.modelYear()), row.version());
	}

}
