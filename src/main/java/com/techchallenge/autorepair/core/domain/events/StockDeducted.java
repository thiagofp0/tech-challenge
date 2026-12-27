package com.techchallenge.autorepair.core.domain.events;

import static com.techchallenge.autorepair.core.domain.base.events.DomainEventRules.require;

import java.time.Instant;
import java.util.UUID;

import com.techchallenge.autorepair.core.domain.base.events.DomainEvent;
import com.techchallenge.autorepair.core.domain.valueobjects.Quantity;

/**
 * Evento "Diminuiu x unidades da peça/insumo no estoque" do Event Storming (ADR-0031). A
 * quantidade em mãos da peça/insumo diminuiu na quantidade usada na OS (fluxo 3.1,
 * ADR-0009). É um fato do estoque: o agregado é o {@code InventoryItem}, e a OS é a que
 * causou a baixa.
 */
public record StockDeducted(UUID inventoryItemId, UUID serviceOrderId, Quantity quantity, Instant occurredAt)
		implements DomainEvent {

	public StockDeducted {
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
