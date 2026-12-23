package com.techchallenge.autorepair.core.domain.commands.serviceorder;

import java.util.UUID;

/**
 * Comando "Inicia serviço no sistema" (fluxo 1.7 do Event Storming; ADR-0017): a OS com o
 * orçamento aprovado cuja execução começa, o que a leva a {@code IN_PROGRESS}.
 * <p>
 * Valida só o que está no pedido (ADR-0019): o id da OS e o funcionário que executa o
 * comando são obrigatórios. A OS estar aguardando com o orçamento aprovado depende dos
 * dados gravados e fica na {@code ServiceOrderApplication}. Qualquer funcionário pode
 * iniciar a execução na fase 1; ele fica registrado no histórico de status (issue #35).
 */
public record StartExecutionCommand(UUID serviceOrderId, UUID employeeId) {

	public StartExecutionCommand {
		ServiceOrderCommandRules.requireServiceOrderId(serviceOrderId);
		ServiceOrderCommandRules.requireEmployeeId(employeeId);
	}

}
