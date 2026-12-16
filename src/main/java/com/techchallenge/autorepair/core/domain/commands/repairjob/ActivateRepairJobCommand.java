package com.techchallenge.autorepair.core.domain.commands.repairjob;

import java.util.UUID;

/**
 * Comando "Reativa o serviço do catálogo" (ADR-0017): o serviço inativado volta a poder
 * ser adicionado a novas OS.
 */
public record ActivateRepairJobCommand(UUID repairJobId) {

	public ActivateRepairJobCommand {
		RepairJobCommandRules.requireId(repairJobId);
	}

}
