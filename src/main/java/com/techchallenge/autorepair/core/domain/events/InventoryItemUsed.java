package com.techchallenge.autorepair.core.domain.events;

import static com.techchallenge.autorepair.core.domain.base.events.DomainEventRules.require;

import java.time.Instant;
import java.util.UUID;

import com.techchallenge.autorepair.core.domain.base.events.DomainEvent;
import com.techchallenge.autorepair.core.domain.valueobjects.Quantity;

/**
 * Evento "Utilizou peça/insumo em OS" do Event Storming (ADR-0031). A peça/insumo reservada
 * foi usada na execução da OS, na quantidade informada (fluxo 3.1, ADR-0009). A política
 * que reage a ele, a baixa no estoque, acontece no próprio comando
 * ({@link InventoryItemStockDeducted}).
 */
public record InventoryItemUsed(
		UUID serviceOrderId, UUID inventoryItemId, Quantity quantity, UUID usedBy, Instant occurredAt)
		implements DomainEvent {

	public InventoryItemUsed {
		require(serviceOrderId, "a OS");
		require(inventoryItemId, "a peça/insumo");
		require(quantity, "a quantidade");
		require(usedBy, "o funcionário");
		require(occurredAt, "o momento do fato");
	}

	@Override
	public UUID aggregateId() {
		return serviceOrderId;
	}

}
