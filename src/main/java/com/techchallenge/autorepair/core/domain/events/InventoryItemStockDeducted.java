package com.techchallenge.autorepair.core.domain.events;

import static com.techchallenge.autorepair.core.domain.base.events.DomainEventRules.require;

import java.time.Instant;
import java.util.UUID;

import com.techchallenge.autorepair.core.domain.base.events.DomainEvent;
import com.techchallenge.autorepair.core.domain.valueobjects.Quantity;

/**
 * Evento "Diminuiu x unidades da peça/insumo no estoque" do Event Storming (ADR-0031): a
 * baixa da quantidade usada numa OS, que diminuiu a quantidade em mãos do item (fluxo 3.1,
 * ADR-0009). É um fato da peça/insumo, o agregado do evento; a OS é a causa.
 */
public record InventoryItemStockDeducted(
		UUID inventoryItemId, UUID serviceOrderId, Quantity quantity, Instant occurredAt)
		implements DomainEvent {

	public InventoryItemStockDeducted {
		require(inventoryItemId, "a peça/insumo");
		require(serviceOrderId, "a OS");
		require(quantity, "a quantidade");
		require(occurredAt, "o momento do fato");
	}

	@Override
	public UUID aggregateId() {
		return inventoryItemId;
	}

}
