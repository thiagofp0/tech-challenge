package com.techchallenge.autorepair.core.domain.commands.repairjob;

import java.util.UUID;

import com.techchallenge.autorepair.core.domain.valueobjects.Money;

/**
 * Comando "Altera os detalhes do serviço" (ADR-0017): o serviço e os novos nome,
 * descrição e preço. A situação (ativo ou inativo) não muda por edição.
 * <p>
 * Valida só o que está no pedido (ADR-0019), com as mesmas regras do cadastro. As
 * regras que dependem do serviço gravado (ele existe, o nome continua único) ficam na
 * {@code RepairJobApplication}.
 */
public record ChangeRepairJobDetailsCommand(UUID repairJobId, String name, String description, Money price) {

	public ChangeRepairJobDetailsCommand {
		RepairJobCommandRules.requireId(repairJobId);
		name = RepairJobCommandRules.requireName(name);
		description = RepairJobCommandRules.normalizeDescription(description);
		RepairJobCommandRules.requirePrice(price);
	}

}
