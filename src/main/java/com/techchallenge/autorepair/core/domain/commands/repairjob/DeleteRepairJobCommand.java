package com.techchallenge.autorepair.core.domain.commands.repairjob;

import java.util.UUID;

/**
 * Comando "Exclui o serviço do catálogo" (ADR-0017). O efeito depende do serviço gravado
 * e fica na {@code RepairJobApplication}: um serviço que nunca foi usado em OS é
 * excluído; um que já foi usado é inativado (docs/modelo-de-dados.md).
 */
public record DeleteRepairJobCommand(UUID repairJobId) {

	public DeleteRepairJobCommand {
		RepairJobCommandRules.requireId(repairJobId);
	}

}
