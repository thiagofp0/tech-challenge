package com.techchallenge.autorepair.core.repositories;

import java.util.Optional;
import java.util.UUID;

import com.techchallenge.autorepair.core.domain.base.query.pagination.Page;
import com.techchallenge.autorepair.core.domain.base.query.pagination.Pagination;
import com.techchallenge.autorepair.core.domain.entities.RepairJob;

/**
 * Port de persistência do agregado {@link RepairJob} (serviço do catálogo). A
 * implementação fica em {@code infrastructure/plugin/repositories}.
 */
public interface RepairJobRepository {

	Optional<RepairJob> findById(UUID id);

	/** Id do serviço com este nome, sem diferenciar maiúsculas, ativo ou não, se houver. */
	Optional<UUID> findIdByName(String name);

	/** O serviço aparece em alguma OS, solicitado ou não pelo cliente. */
	boolean isUsedInAnyServiceOrder(UUID id);

	/**
	 * Grava o serviço: insere se ele ainda não tem versão, senão atualiza conferindo a
	 * versão lida (lock otimista). Devolve o serviço com a versão nova.
	 */
	RepairJob save(RepairJob repairJob);

	/** Exclui o serviço, conferindo a versão lida (lock otimista). */
	void delete(RepairJob repairJob);

	/**
	 * Serviços ordenados por nome, com filtros opcionais de trecho do nome e de situação
	 * ({@code null} = sem filtro).
	 */
	Page<RepairJob> search(String nameContains, Boolean active, Pagination pagination);

}
