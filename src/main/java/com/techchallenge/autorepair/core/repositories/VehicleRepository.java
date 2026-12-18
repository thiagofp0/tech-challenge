package com.techchallenge.autorepair.core.repositories;

import java.util.Optional;
import java.util.UUID;

import com.techchallenge.autorepair.core.domain.base.query.pagination.Page;
import com.techchallenge.autorepair.core.domain.base.query.pagination.Pagination;
import com.techchallenge.autorepair.core.domain.entities.Vehicle;
import com.techchallenge.autorepair.core.domain.valueobjects.LicensePlate;

/**
 * Port de persistência do agregado {@link Vehicle}. A implementação fica em
 * {@code infrastructure/plugin/repositories}.
 */
public interface VehicleRepository {

	Optional<Vehicle> findById(UUID id);

	/** Id do veículo com esta placa, se houver. A placa é única no sistema. */
	Optional<UUID> findIdByLicensePlate(LicensePlate licensePlate);

	/** O veículo aparece em alguma OS, em qualquer status. */
	boolean hasAnyServiceOrder(UUID id);

	/**
	 * Grava o veículo: insere se ele ainda não tem versão, senão atualiza conferindo a
	 * versão lida (lock otimista). Devolve o veículo com a versão nova.
	 */
	Vehicle save(Vehicle vehicle);

	/** Exclui o veículo, conferindo a versão lida (lock otimista). */
	void delete(Vehicle vehicle);

	/**
	 * Veículos ordenados pela placa, com filtros opcionais de dono e de placa exata
	 * ({@code null} = sem filtro).
	 */
	Page<Vehicle> search(UUID customerId, LicensePlate licensePlate, Pagination pagination);

}
