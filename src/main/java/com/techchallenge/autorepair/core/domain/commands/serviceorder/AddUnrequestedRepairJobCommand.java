package com.techchallenge.autorepair.core.domain.commands.serviceorder;

import java.util.UUID;

/**
 * Comando "Adiciona serviço não solicitado pelo cliente à OS" (fluxo 1.4 do Event
 * Storming; ADR-0017): um serviço do catálogo que o mecânico encontrou como necessário
 * sem o cliente ter pedido, com a quantidade, e o funcionário que o adiciona (o id vem do
 * token).
 * <p>
 * Valida só o que está no pedido (ADR-0019), com as mesmas regras do
 * {@link AddRequestedRepairJobCommand}; as regras que dependem dos dados gravados ficam na
 * {@code ServiceOrderApplication}.
 */
public record AddUnrequestedRepairJobCommand(UUID serviceOrderId, UUID repairJobId, int quantity, UUID employeeId) {

	public AddUnrequestedRepairJobCommand {
		ServiceOrderCommandRules.requireServiceOrderId(serviceOrderId);
		ServiceOrderCommandRules.requireRepairJobId(repairJobId);
		ServiceOrderCommandRules.requireRepairJobQuantity(quantity);
		ServiceOrderCommandRules.requireEmployeeId(employeeId);
	}

	/** Comando com a quantidade opcional do pedido: ausente vale 1. */
	public static AddUnrequestedRepairJobCommand of(UUID serviceOrderId, UUID repairJobId, Integer quantity,
			UUID employeeId) {
		return new AddUnrequestedRepairJobCommand(serviceOrderId, repairJobId,
				ServiceOrderCommandRules.requireRepairJobQuantity(quantity), employeeId);
	}

}
