package com.techchallenge.autorepair.core.domain.commands.vehicle;

import java.util.UUID;

import com.techchallenge.autorepair.core.domain.entities.Vehicle;
import com.techchallenge.autorepair.core.domain.valueobjects.LicensePlate;
import com.techchallenge.autorepair.core.domain.valueobjects.ModelYear;

/**
 * Comando "Finaliza cadastro do veículo" (fluxo 1.2 do Event Storming; ADR-0017), depois
 * de "Inicia cadastro do veículo" e da política "Validar placa do veículo": a
 * {@link LicensePlate} chega aqui já validada (padrão antigo ou Mercosul).
 * <p>
 * Valida só o que está no pedido (ADR-0019): dono, placa e ano informados, marca com até
 * {@value Vehicle#BRAND_MAX_LENGTH} caracteres e modelo com até
 * {@value Vehicle#MODEL_MAX_LENGTH}. O dono existir e a placa ser única dependem dos
 * dados gravados e ficam na {@code VehicleApplication}.
 */
public record RegisterVehicleCommand(UUID customerId, LicensePlate licensePlate, String brand, String model,
		ModelYear modelYear) {

	public RegisterVehicleCommand {
		VehicleCommandRules.requireCustomerId(customerId);
		VehicleCommandRules.requireLicensePlate(licensePlate);
		brand = VehicleCommandRules.requireBrand(brand);
		model = VehicleCommandRules.requireModel(model);
		VehicleCommandRules.requireModelYear(modelYear);
	}

}
