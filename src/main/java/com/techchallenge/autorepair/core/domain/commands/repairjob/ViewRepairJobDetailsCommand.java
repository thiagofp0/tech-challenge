package com.techchallenge.autorepair.core.domain.commands.repairjob;

import java.util.UUID;

/** Comando "Visualiza os detalhes do serviço" do catálogo (ADR-0017). */
public record ViewRepairJobDetailsCommand(UUID repairJobId) {

	public ViewRepairJobDetailsCommand {
		RepairJobCommandRules.requireId(repairJobId);
	}

}
