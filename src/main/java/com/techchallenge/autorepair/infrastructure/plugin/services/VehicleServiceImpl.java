package com.techchallenge.autorepair.infrastructure.plugin.services;

import java.util.Optional;
import java.util.UUID;

import com.techchallenge.autorepair.core.domain.base.query.pagination.Page;
import com.techchallenge.autorepair.core.domain.base.query.pagination.Pagination;
import com.techchallenge.autorepair.core.domain.entities.Vehicle;
import com.techchallenge.autorepair.core.domain.valueobjects.LicensePlate;
import com.techchallenge.autorepair.core.repositories.VehicleRepository;
import com.techchallenge.autorepair.core.services.VehicleService;
import org.springframework.stereotype.Component;

/**
 * Operações técnicas do veículo (ADR-0016). Por enquanto todas vão ao
 * {@link VehicleRepository}; cada uma é um único comando SQL, atômico por si só. Se outra
 * requisição gravar a mesma placa ao mesmo tempo, a {@code UNIQUE} da placa recusa; se
 * uma OS for aberta entre a conferência e a exclusão, a FK {@code RESTRICT} impede a
 * exclusão; se o cliente dono for excluído antes da gravação, a FK recusa (409 na API).
 */
@Component
public class VehicleServiceImpl implements VehicleService {

	private final VehicleRepository vehicleRepository;

	public VehicleServiceImpl(VehicleRepository vehicleRepository) {
		this.vehicleRepository = vehicleRepository;
	}

	@Override
	public Optional<Vehicle> findVehicle(UUID id) {
		return vehicleRepository.findById(id);
	}

	@Override
	public Optional<UUID> findVehicleIdByLicensePlate(LicensePlate licensePlate) {
		return vehicleRepository.findIdByLicensePlate(licensePlate);
	}

	@Override
	public boolean hasAnyServiceOrder(UUID id) {
		return vehicleRepository.hasAnyServiceOrder(id);
	}

	@Override
	public Vehicle save(Vehicle vehicle) {
		return vehicleRepository.save(vehicle);
	}

	@Override
	public void delete(Vehicle vehicle) {
		vehicleRepository.delete(vehicle);
	}

	@Override
	public Page<Vehicle> search(UUID customerId, LicensePlate licensePlate, Pagination pagination) {
		return vehicleRepository.search(customerId, licensePlate, pagination);
	}

}
