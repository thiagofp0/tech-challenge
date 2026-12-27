package com.techchallenge.autorepair.core.domain.commands.serviceorder;

import java.util.UUID;

import com.techchallenge.autorepair.core.domain.exceptions.DomainException;
import com.techchallenge.autorepair.core.domain.valueobjects.Quantity;

/**
 * Comando "Utiliza peça/insumo na OS" (fluxo 3.1 do Event Storming; ADR-0009, ADR-0017):
 * a peça/insumo reservada para a OS que foi usada no serviço, com a quantidade de fato
 * usada, na unidade de medida do item, e o funcionário que registra o uso (o id vem do
 * token).
 * <p>
 * Valida só o que está no pedido (ADR-0019): os ids são obrigatórios e a quantidade usada é
 * obrigatória e maior que zero (o que não foi usado tem a reserva liberada pelo
 * {@link ReleaseInventoryItemReservationCommand}). A OS estar em execução, a peça/insumo
 * estar reservada nela e a quantidade caber na reserva e na unidade do item dependem dos
 * dados gravados e ficam na {@code ServiceOrderApplication}.
 */
public record UseInventoryItemCommand(UUID serviceOrderId, UUID inventoryItemId, Quantity usedQuantity,
		UUID employeeId) {

	public UseInventoryItemCommand {
		ServiceOrderCommandRules.requireServiceOrderId(serviceOrderId);
		ServiceOrderCommandRules.requireInventoryItemId(inventoryItemId);
		if (usedQuantity == null || usedQuantity.isZero()) {
			throw new DomainException("A quantidade usada da peça/insumo deve ser maior que zero.");
		}
		ServiceOrderCommandRules.requireEmployeeId(employeeId);
	}

}
