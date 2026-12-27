package com.techchallenge.autorepair.core.domain.commands.serviceorder;

import java.util.UUID;

/**
 * Comando "Não utiliza peça/insumo na OS" (fluxo 3.1 do Event Storming; ADR-0009,
 * ADR-0017): a peça/insumo reservada para a OS que não será usada no serviço, cuja reserva
 * é liberada, e o funcionário que a libera (o id vem do token).
 * <p>
 * Valida só o que está no pedido (ADR-0019): os ids são obrigatórios. A OS estar em
 * execução e a peça/insumo estar reservada nela dependem dos dados gravados e ficam na
 * {@code ServiceOrderApplication}.
 */
public record ReleaseInventoryItemReservationCommand(UUID serviceOrderId, UUID inventoryItemId, UUID employeeId) {

	public ReleaseInventoryItemReservationCommand {
		ServiceOrderCommandRules.requireServiceOrderId(serviceOrderId);
		ServiceOrderCommandRules.requireInventoryItemId(inventoryItemId);
		ServiceOrderCommandRules.requireEmployeeId(employeeId);
	}

}
