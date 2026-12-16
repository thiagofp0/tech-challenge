package com.techchallenge.autorepair.core.domain.commands.repairjob;

import com.techchallenge.autorepair.core.domain.entities.RepairJob;
import com.techchallenge.autorepair.core.domain.valueobjects.Money;

/**
 * Comando "Cadastra serviço no catálogo" (requisito do enunciado, fora dos fluxos do
 * Event Storming; ADR-0017).
 * <p>
 * Valida só o que está no pedido (ADR-0019): nome obrigatório com até
 * {@value RepairJob#NAME_MAX_LENGTH} caracteres e preço informado. A unicidade do nome
 * depende dos serviços já cadastrados e fica na {@code RepairJobApplication}. Nome e
 * descrição chegam sem espaços nas pontas, e uma descrição em branco vira ausente.
 */
public record RegisterRepairJobCommand(String name, String description, Money price) {

	public RegisterRepairJobCommand {
		name = RepairJobCommandRules.requireName(name);
		description = RepairJobCommandRules.normalizeDescription(description);
		RepairJobCommandRules.requirePrice(price);
	}

}
