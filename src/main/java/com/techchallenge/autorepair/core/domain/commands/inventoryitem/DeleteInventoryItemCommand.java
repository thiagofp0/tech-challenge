package com.techchallenge.autorepair.core.domain.commands.inventoryitem;

import java.util.UUID;

/**
 * Comando "Exclui o cadastro do item" (fluxo 3.2 do Event Storming, ADR-0017). As
 * regras da exclusão (sem reserva e sem aparecer em nenhuma OS, ADR-0009) dependem do
 * item gravado e ficam na {@code InventoryItemApplication}.
 */
public record DeleteInventoryItemCommand(UUID inventoryItemId) {

	public DeleteInventoryItemCommand {
		InventoryItemCommandRules.requireId(inventoryItemId);
	}

}
