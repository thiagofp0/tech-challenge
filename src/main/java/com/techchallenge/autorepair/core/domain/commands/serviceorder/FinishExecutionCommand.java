package com.techchallenge.autorepair.core.domain.commands.serviceorder;

import java.util.UUID;

/**
 * Comando "Finaliza o serviço no veículo" (fluxo 1.7 do Event Storming; ADR-0017): a OS
 * em execução cujo serviço termina, o que a leva a {@code FINISHED} e avisa o cliente.
 * <p>
 * Valida só o que está no pedido (ADR-0019): o id da OS e o funcionário que executa o
 * comando são obrigatórios. A OS estar em execução depende dos dados gravados e fica na
 * {@code ServiceOrderApplication}. Qualquer funcionário pode finalizar a execução na fase
 * 1; ele fica registrado no histórico de status (issue #35).
 */
public record FinishExecutionCommand(UUID serviceOrderId, UUID employeeId) {

	public FinishExecutionCommand {
		ServiceOrderCommandRules.requireServiceOrderId(serviceOrderId);
		ServiceOrderCommandRules.requireEmployeeId(employeeId);
	}

}
