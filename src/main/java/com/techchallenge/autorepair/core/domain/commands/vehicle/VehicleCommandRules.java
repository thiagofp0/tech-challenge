package com.techchallenge.autorepair.core.domain.commands.vehicle;

import java.util.UUID;

import com.techchallenge.autorepair.core.domain.entities.Vehicle;
import com.techchallenge.autorepair.core.domain.exceptions.DomainException;
import com.techchallenge.autorepair.core.domain.valueobjects.LicensePlate;
import com.techchallenge.autorepair.core.domain.valueobjects.ModelYear;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;

/**
 * Regras de entrada repetidas nos comandos do veículo, para a mesma regra ter a mesma
 * mensagem em todos eles. Só olha o valor recebido, nunca dados gravados (ADR-0019).
 * Visível apenas dentro do pacote dos comandos.
 */
@NoArgsConstructor(access = AccessLevel.PRIVATE)
final class VehicleCommandRules {

	static void requireId(UUID vehicleId) {
		if (vehicleId == null) {
			throw new DomainException("O identificador do veículo é obrigatório.");
		}
	}

	static void requireCustomerId(UUID customerId) {
		if (customerId == null) {
			throw new DomainException("O cliente dono do veículo é obrigatório.");
		}
	}

	static void requireLicensePlate(LicensePlate licensePlate) {
		if (licensePlate == null) {
			throw new DomainException("A placa do veículo é obrigatória.");
		}
	}

	static String requireBrand(String brand) {
		String trimmed = brand == null ? "" : brand.strip();
		if (trimmed.isEmpty()) {
			throw new DomainException("A marca do veículo é obrigatória.");
		}
		if (trimmed.length() > Vehicle.BRAND_MAX_LENGTH) {
			throw new DomainException(
					"A marca do veículo deve ter no máximo " + Vehicle.BRAND_MAX_LENGTH + " caracteres.");
		}
		return trimmed;
	}

	static String requireModel(String model) {
		String trimmed = model == null ? "" : model.strip();
		if (trimmed.isEmpty()) {
			throw new DomainException("O modelo do veículo é obrigatório.");
		}
		if (trimmed.length() > Vehicle.MODEL_MAX_LENGTH) {
			throw new DomainException(
					"O modelo do veículo deve ter no máximo " + Vehicle.MODEL_MAX_LENGTH + " caracteres.");
		}
		return trimmed;
	}

	static void requireModelYear(ModelYear modelYear) {
		if (modelYear == null) {
			throw new DomainException("O ano do modelo é obrigatório.");
		}
	}

}
