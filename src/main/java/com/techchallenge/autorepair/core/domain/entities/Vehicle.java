package com.techchallenge.autorepair.core.domain.entities;

import java.util.UUID;

import com.techchallenge.autorepair.core.domain.exceptions.DomainException;
import com.techchallenge.autorepair.core.domain.valueobjects.LicensePlate;
import com.techchallenge.autorepair.core.domain.valueobjects.ModelYear;
import lombok.EqualsAndHashCode;
import lombok.Getter;

/**
 * Veículo, raiz do agregado {@code Vehicle}: o bem do cliente sobre o qual o serviço é
 * feito, identificado pela placa. Aponta para o dono ({@code Customer}) só pelo id, e as
 * OS apontam para ele também só pelo id.
 * <p>
 * Imutável e sem operações (ADR-0019): o construtor garante que toda instância é válida
 * (dono e placa informados, marca com até {@value #BRAND_MAX_LENGTH} caracteres, modelo
 * com até {@value #MODEL_MAX_LENGTH} e ano do modelo; os value objects já validaram a
 * placa e o ano). As regras que dependem de outros dados (dono existente, placa única,
 * exclusão só sem OS) ficam na {@code VehicleApplication}, que cria uma nova instância
 * com o estado resultante, inclusive na transferência para outro cliente.
 * <p>
 * {@code version} é o controle de concorrência do agregado (lock otimista): nulo num
 * veículo recém-cadastrado, preenchido quando o veículo vem do armazenamento.
 */
@Getter
@EqualsAndHashCode(onlyExplicitlyIncluded = true)
public class Vehicle {

	public static final int BRAND_MAX_LENGTH = 50;
	public static final int MODEL_MAX_LENGTH = 80;

	@EqualsAndHashCode.Include
	private final UUID id;
	private final UUID customerId;
	private final LicensePlate licensePlate;
	private final String brand;
	private final String model;
	private final ModelYear modelYear;
	private final Long version;

	public Vehicle(UUID id, UUID customerId, LicensePlate licensePlate, String brand, String model,
			ModelYear modelYear, Long version) {
		if (id == null) {
			throw new DomainException("O identificador do veículo é obrigatório.");
		}
		this.id = id;
		if (customerId == null) {
			throw new DomainException("O cliente dono do veículo é obrigatório.");
		}
		this.customerId = customerId;
		if (licensePlate == null) {
			throw new DomainException("A placa do veículo é obrigatória.");
		}
		this.licensePlate = licensePlate;
		this.brand = requireBrand(brand);
		this.model = requireModel(model);
		if (modelYear == null) {
			throw new DomainException("O ano do modelo é obrigatório.");
		}
		this.modelYear = modelYear;
		this.version = version;
	}

	/**
	 * Estado inicial de um veículo no comando "Finaliza cadastro do veículo": id novo e
	 * ainda sem versão.
	 */
	public static Vehicle register(UUID customerId, LicensePlate licensePlate, String brand, String model,
			ModelYear modelYear) {
		return new Vehicle(UUID.randomUUID(), customerId, licensePlate, brand, model, modelYear, null);
	}

	private static String requireBrand(String brand) {
		String trimmed = brand == null ? "" : brand.strip();
		if (trimmed.isEmpty()) {
			throw new DomainException("A marca do veículo é obrigatória.");
		}
		if (trimmed.length() > BRAND_MAX_LENGTH) {
			throw new DomainException("A marca do veículo deve ter no máximo " + BRAND_MAX_LENGTH + " caracteres.");
		}
		return trimmed;
	}

	private static String requireModel(String model) {
		String trimmed = model == null ? "" : model.strip();
		if (trimmed.isEmpty()) {
			throw new DomainException("O modelo do veículo é obrigatório.");
		}
		if (trimmed.length() > MODEL_MAX_LENGTH) {
			throw new DomainException("O modelo do veículo deve ter no máximo " + MODEL_MAX_LENGTH + " caracteres.");
		}
		return trimmed;
	}

}
