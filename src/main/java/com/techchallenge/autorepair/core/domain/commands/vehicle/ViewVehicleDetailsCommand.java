package com.techchallenge.autorepair.core.domain.commands.vehicle;

import java.util.UUID;

/** Comando "Visualiza os dados do veículo" (ADR-0017). */
public record ViewVehicleDetailsCommand(UUID vehicleId) {

	public ViewVehicleDetailsCommand {
		VehicleCommandRules.requireId(vehicleId);
	}

}
