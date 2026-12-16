package com.techchallenge.autorepair.core.domain.commands.inventoryitem;

import java.util.UUID;

/**
 * Comando "Visualiza os detalhes do item" (fluxo 3.2 do Event Storming, modelo de
 * leitura "Tela de detalhes do item", ADR-0017).
 */
public record ViewInventoryItemDetailsCommand(UUID inventoryItemId) {

	public ViewInventoryItemDetailsCommand {
		InventoryItemCommandRules.requireId(inventoryItemId);
	}

}
