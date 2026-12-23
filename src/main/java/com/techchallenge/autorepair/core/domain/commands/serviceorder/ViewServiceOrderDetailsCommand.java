package com.techchallenge.autorepair.core.domain.commands.serviceorder;

import java.util.UUID;

/**
 * Consulta do "Detalhe da OS": a OS com os serviços, as peças/insumos, o orçamento e o
 * histórico de status (ADR-0017, issue #36).
 */
public record ViewServiceOrderDetailsCommand(UUID serviceOrderId) {

	public ViewServiceOrderDetailsCommand {
		ServiceOrderCommandRules.requireServiceOrderId(serviceOrderId);
	}

}
