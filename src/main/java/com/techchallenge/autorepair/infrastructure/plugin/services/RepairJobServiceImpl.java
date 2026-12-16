package com.techchallenge.autorepair.infrastructure.plugin.services;

import java.util.Optional;
import java.util.UUID;

import com.techchallenge.autorepair.core.domain.base.query.pagination.Page;
import com.techchallenge.autorepair.core.domain.base.query.pagination.Pagination;
import com.techchallenge.autorepair.core.domain.entities.RepairJob;
import com.techchallenge.autorepair.core.repositories.RepairJobRepository;
import com.techchallenge.autorepair.core.services.RepairJobService;
import org.springframework.stereotype.Component;

/**
 * Operações técnicas do catálogo de serviços (ADR-0016). Por enquanto todas vão ao
 * {@link RepairJobRepository}; se o catálogo ganhar mais passos técnicos (ex.: histórico
 * de preços), é aqui que a ordem deles é orquestrada. Cada operação é um único comando
 * SQL, atômico por si só.
 */
@Component
public class RepairJobServiceImpl implements RepairJobService {

	private final RepairJobRepository repairJobRepository;

	public RepairJobServiceImpl(RepairJobRepository repairJobRepository) {
		this.repairJobRepository = repairJobRepository;
	}

	@Override
	public Optional<RepairJob> findRepairJob(UUID id) {
		return repairJobRepository.findById(id);
	}

	@Override
	public Optional<UUID> findRepairJobIdByName(String name) {
		return repairJobRepository.findIdByName(name);
	}

	@Override
	public boolean isUsedInAnyServiceOrder(UUID id) {
		return repairJobRepository.isUsedInAnyServiceOrder(id);
	}

	@Override
	public RepairJob save(RepairJob repairJob) {
		return repairJobRepository.save(repairJob);
	}

	@Override
	public void delete(RepairJob repairJob) {
		repairJobRepository.delete(repairJob);
	}

	@Override
	public Page<RepairJob> search(String nameContains, Boolean active, Pagination pagination) {
		return repairJobRepository.search(nameContains, active, pagination);
	}

}
