package com.techchallenge.autorepair.core.domain.commands.vehicle;

import java.util.UUID;

/**
 * Comando "Transfere o veículo para outro cliente" (ADR-0017), quando o bem muda de dono
 * (ex.: foi vendido a outro cliente da oficina). As OS já abertas continuam com o cliente
 * que foi atendido nelas.
 * <p>
 * Valida só o que está no pedido (ADR-0019). O novo dono existir e ser diferente do atual
 * dependem dos dados gravados e ficam na {@code VehicleApplication}.
 */
public record TransferVehicleCommand(UUID vehicleId, UUID newCustomerId) {

	public TransferVehicleCommand {
		VehicleCommandRules.requireId(vehicleId);
		VehicleCommandRules.requireCustomerId(newCustomerId);
	}

}
