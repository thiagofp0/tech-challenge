package com.techchallenge.autorepair.core.domain.commands.vehicle;

import java.util.UUID;

/**
 * Comando "Exclui o cadastro do veículo" (ADR-0017). Se a exclusão é permitida depende do
 * que está gravado (OS do veículo) e fica na {@code VehicleApplication}.
 */
public record DeleteVehicleCommand(UUID vehicleId) {

	public DeleteVehicleCommand {
		VehicleCommandRules.requireId(vehicleId);
	}

}
