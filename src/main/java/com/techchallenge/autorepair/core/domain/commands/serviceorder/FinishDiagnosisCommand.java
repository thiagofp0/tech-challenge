package com.techchallenge.autorepair.core.domain.commands.serviceorder;

import java.util.UUID;

/**
 * Comando "Finaliza o diagnóstico no sistema" (fluxo 1.5 do Event Storming; ADR-0017): a
 * OS cujo diagnóstico termina, o que gera o orçamento e a coloca em
 * {@code AWAITING_APPROVAL}.
 * <p>
 * Valida só o que está no pedido (ADR-0019): o id da OS e o funcionário que executa o
 * comando são obrigatórios. A OS estar em diagnóstico depende dos dados gravados e fica na
 * {@code ServiceOrderApplication}. Qualquer funcionário pode finalizar o diagnóstico na
 * fase 1 (ADR-0022); ele fica registrado no histórico de status (issue #35).
 */
public record FinishDiagnosisCommand(UUID serviceOrderId, UUID employeeId) {

	public FinishDiagnosisCommand {
		ServiceOrderCommandRules.requireServiceOrderId(serviceOrderId);
		ServiceOrderCommandRules.requireEmployeeId(employeeId);
	}

}
