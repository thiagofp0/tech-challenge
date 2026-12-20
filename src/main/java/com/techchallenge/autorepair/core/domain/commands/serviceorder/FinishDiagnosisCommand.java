package com.techchallenge.autorepair.core.domain.commands.serviceorder;

import java.util.UUID;

/**
 * Comando "Finaliza o diagnóstico no sistema" (fluxo 1.5 do Event Storming; ADR-0017): a
 * OS cujo diagnóstico termina, o que gera o orçamento e a coloca em
 * {@code AWAITING_APPROVAL}.
 * <p>
 * Valida só o que está no pedido (ADR-0019): o id da OS é obrigatório. A OS estar em
 * diagnóstico depende dos dados gravados e fica na {@code ServiceOrderApplication}.
 * Qualquer funcionário pode finalizar o diagnóstico na fase 1, como na inclusão de itens
 * (ADR-0022), por isso o comando não leva o funcionário.
 */
public record FinishDiagnosisCommand(UUID serviceOrderId) {

	public FinishDiagnosisCommand {
		ServiceOrderCommandRules.requireServiceOrderId(serviceOrderId);
	}

}
