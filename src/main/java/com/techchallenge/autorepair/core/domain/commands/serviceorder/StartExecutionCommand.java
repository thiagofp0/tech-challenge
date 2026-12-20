package com.techchallenge.autorepair.core.domain.commands.serviceorder;

import java.util.UUID;

/**
 * Comando "Inicia serviço no sistema" (fluxo 1.7 do Event Storming; ADR-0017): a OS com o
 * orçamento aprovado cuja execução começa, o que a leva a {@code IN_PROGRESS}.
 * <p>
 * Valida só o que está no pedido (ADR-0019): o id da OS é obrigatório. A OS estar
 * aguardando com o orçamento aprovado depende dos dados gravados e fica na
 * {@code ServiceOrderApplication}. Qualquer funcionário pode iniciar a execução na fase 1,
 * como no fim do diagnóstico, por isso o comando não leva o funcionário.
 */
public record StartExecutionCommand(UUID serviceOrderId) {

	public StartExecutionCommand {
		ServiceOrderCommandRules.requireServiceOrderId(serviceOrderId);
	}

}
