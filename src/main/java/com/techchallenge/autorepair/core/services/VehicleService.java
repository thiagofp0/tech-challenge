package com.techchallenge.autorepair.core.services;

import java.util.Optional;
import java.util.UUID;

import com.techchallenge.autorepair.core.domain.base.query.pagination.Page;
import com.techchallenge.autorepair.core.domain.base.query.pagination.Pagination;
import com.techchallenge.autorepair.core.domain.entities.Vehicle;
import com.techchallenge.autorepair.core.domain.valueobjects.LicensePlate;

/**
 * Ponte entre o core e a infraestrutura para o veículo (ADR-0016). A
 * {@code VehicleApplication} decide as regras e chama este serviço para buscar os dados
 * de que elas precisam e para gravar o resultado, sem saber como isso é feito: isso fica
 * no {@code VehicleServiceImpl}, em {@code infrastructure}.
 */
public interface VehicleService {

	Optional<Vehicle> findVehicle(UUID id);

	/** Id do veículo com esta placa, se houver. A placa é única no sistema. */
	Optional<UUID> findVehicleIdByLicensePlate(LicensePlate licensePlate);

	/** O veículo aparece em alguma OS, em qualquer status. */
	boolean hasAnyServiceOrder(UUID id);

	/** Grava o veículo novo ou alterado e devolve o veículo com a versão nova. */
	Vehicle save(Vehicle vehicle);

	void delete(Vehicle vehicle);

	/**
	 * Veículos ordenados pela placa, com filtros opcionais de dono e de placa exata
	 * ({@code null} = sem filtro).
	 */
	Page<Vehicle> search(UUID customerId, LicensePlate licensePlate, Pagination pagination);

}
