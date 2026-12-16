package com.techchallenge.autorepair.core.domain.commands.inventoryitem;

import java.util.UUID;

import com.techchallenge.autorepair.core.domain.exceptions.DomainException;
import com.techchallenge.autorepair.core.domain.valueobjects.Quantity;

/**
 * Comando "Adicionar mais exemplares do item no estoque" (fluxo 3.1 do Event Storming,
 * ADR-0017): o item e a quantidade que entra, na unidade de medida do item.
 * <p>
 * Valida só o que está no pedido (ADR-0019): a quantidade é maior que zero. Se ela é
 * aceita pela unidade do item (inteira para {@code UNIT}) depende do item gravado e
 * fica na {@code InventoryItemApplication}.
 */
public record AddStockCommand(UUID inventoryItemId, Quantity quantity) {

	public AddStockCommand {
		InventoryItemCommandRules.requireId(inventoryItemId);
		if (quantity == null || quantity.isZero()) {
			throw new DomainException("A quantidade da entrada de estoque deve ser maior que zero.");
		}
	}

}
