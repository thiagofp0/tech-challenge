package com.techchallenge.autorepair.core.domain.commands.serviceorder;

import java.util.UUID;

/**
 * Comando "Adiciona serviço solicitado pelo cliente à OS" (fluxo 1.4 do Event Storming;
 * ADR-0017): um serviço do catálogo que o cliente pediu, com a quantidade, e o
 * funcionário que o adiciona (o id vem do token).
 * <p>
 * Valida só o que está no pedido (ADR-0019): os ids são obrigatórios e a quantidade,
 * opcional, vale 1 quando ausente e precisa ser maior que zero. A OS e o serviço
 * existirem, o serviço estar ativo e ainda não estar na OS, e a OS estar recebida ou em
 * diagnóstico dependem dos dados gravados e ficam na {@code ServiceOrderApplication}.
 */
public record AddRequestedRepairJobCommand(UUID serviceOrderId, UUID repairJobId, int quantity, UUID employeeId) {

	public AddRequestedRepairJobCommand {
		ServiceOrderCommandRules.requireServiceOrderId(serviceOrderId);
		ServiceOrderCommandRules.requireRepairJobId(repairJobId);
		ServiceOrderCommandRules.requireRepairJobQuantity(quantity);
		ServiceOrderCommandRules.requireEmployeeId(employeeId);
	}

	/** Comando com a quantidade opcional do pedido: ausente vale 1. */
	public static AddRequestedRepairJobCommand of(UUID serviceOrderId, UUID repairJobId, Integer quantity,
			UUID employeeId) {
		return new AddRequestedRepairJobCommand(serviceOrderId, repairJobId,
				ServiceOrderCommandRules.requireRepairJobQuantity(quantity), employeeId);
	}

}
