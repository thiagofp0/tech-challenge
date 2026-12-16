package com.techchallenge.autorepair.core.domain.commands.repairjob;

import com.techchallenge.autorepair.core.domain.base.query.pagination.Pagination;
import com.techchallenge.autorepair.core.domain.entities.RepairJob;
import com.techchallenge.autorepair.core.domain.exceptions.DomainException;

/**
 * Comando "Identifica o serviço no catálogo" sobre o modelo de leitura "Listagem do
 * catálogo de serviços" (ADR-0017).
 * <p>
 * Os filtros são opcionais: um trecho do nome (sem diferenciar maiúsculas) e a situação
 * ({@code true} só ativos, {@code false} só inativos, ausente todos). Um trecho em
 * branco vira ausente. A página é obrigatória (ADR-0018).
 */
public record SearchRepairJobsCommand(String nameContains, Boolean active, Pagination pagination) {

	public SearchRepairJobsCommand {
		nameContains = nameContains == null || nameContains.isBlank() ? null : nameContains.strip();
		if (nameContains != null && nameContains.length() > RepairJob.NAME_MAX_LENGTH) {
			throw new DomainException(
					"O trecho do nome pesquisado deve ter no máximo " + RepairJob.NAME_MAX_LENGTH + " caracteres.");
		}
		if (pagination == null) {
			throw new DomainException("A paginação é obrigatória.");
		}
	}

}
