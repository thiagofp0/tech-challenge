package com.techchallenge.autorepair.core.services;

import java.util.Optional;
import java.util.UUID;

import com.techchallenge.autorepair.core.domain.base.query.pagination.Page;
import com.techchallenge.autorepair.core.domain.base.query.pagination.Pagination;
import com.techchallenge.autorepair.core.domain.entities.RepairJob;

/**
 * Ponte entre o core e a infraestrutura para o catálogo de serviços (ADR-0016). A
 * {@code RepairJobApplication} decide as regras e chama este serviço para buscar os
 * dados de que elas precisam e para gravar o resultado, sem saber como isso é feito:
 * isso fica no {@code RepairJobServiceImpl}, em {@code infrastructure}.
 */
public interface RepairJobService {

	Optional<RepairJob> findRepairJob(UUID id);

	/** Id do serviço com este nome, sem diferenciar maiúsculas, ativo ou não, se houver. */
	Optional<UUID> findRepairJobIdByName(String name);

	/** O serviço aparece em alguma OS, solicitado ou não pelo cliente. */
	boolean isUsedInAnyServiceOrder(UUID id);

	/** Grava o serviço novo ou alterado e devolve o serviço com a versão nova. */
	RepairJob save(RepairJob repairJob);

	void delete(RepairJob repairJob);

	/**
	 * Serviços ordenados por nome, com filtros opcionais de trecho do nome e de situação
	 * ({@code null} = sem filtro).
	 */
	Page<RepairJob> search(String nameContains, Boolean active, Pagination pagination);

}
