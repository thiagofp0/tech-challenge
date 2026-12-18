package com.techchallenge.autorepair.core.domain.commands.vehicle;

import java.util.UUID;

import com.techchallenge.autorepair.core.domain.valueobjects.LicensePlate;
import com.techchallenge.autorepair.core.domain.valueobjects.ModelYear;

/**
 * Comando "Altera os dados do veículo" (ADR-0017): o veículo e a nova placa, marca,
 * modelo e ano. A placa pode mudar, por exemplo na conversão para o padrão Mercosul ou
 * para corrigir um erro de digitação. O dono não muda aqui: isso é a transferência
 * ({@link TransferVehicleCommand}).
 * <p>
 * Valida só o que está no pedido (ADR-0019), com as mesmas regras do cadastro. As regras
 * que dependem do veículo gravado (ele existe, a placa continua única) ficam na
 * {@code VehicleApplication}.
 */
public record ChangeVehicleDetailsCommand(UUID vehicleId, LicensePlate licensePlate, String brand, String model,
		ModelYear modelYear) {

	public ChangeVehicleDetailsCommand {
		VehicleCommandRules.requireId(vehicleId);
		VehicleCommandRules.requireLicensePlate(licensePlate);
		brand = VehicleCommandRules.requireBrand(brand);
		model = VehicleCommandRules.requireModel(model);
		VehicleCommandRules.requireModelYear(modelYear);
	}

}
