package com.techchallenge.autorepair.core.domain.commands.serviceorder;

import java.util.UUID;

import com.techchallenge.autorepair.core.domain.exceptions.DomainException;
import com.techchallenge.autorepair.core.domain.valueobjects.Quantity;

/**
 * Comando "Adiciona peça/insumo à OS" (fluxos 1.4 e 3.1 do Event Storming; ADR-0017):
 * uma peça ou insumo do estoque a reservar para a OS, com a quantidade na unidade de
 * medida do item, e o funcionário que o adiciona (o id vem do token).
 * <p>
 * Valida só o que está no pedido (ADR-0019): os ids são obrigatórios e a quantidade é
 * obrigatória e maior que zero. A quantidade ser aceita pela unidade do item (inteira
 * para {@code UNIT}), haver disponível suficiente e a OS estar recebida ou em diagnóstico
 * dependem dos dados gravados e ficam na {@code ServiceOrderApplication}.
 */
public record AddInventoryItemCommand(UUID serviceOrderId, UUID inventoryItemId, Quantity quantity,
		UUID employeeId) {

	public AddInventoryItemCommand {
		ServiceOrderCommandRules.requireServiceOrderId(serviceOrderId);
		if (inventoryItemId == null) {
			throw new DomainException("A peça/insumo do estoque é obrigatória.");
		}
		if (quantity == null || quantity.isZero()) {
			throw new DomainException("A quantidade da peça/insumo na OS deve ser maior que zero.");
		}
		ServiceOrderCommandRules.requireEmployeeId(employeeId);
	}

}
