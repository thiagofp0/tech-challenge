package com.techchallenge.autorepair.core.domain.events;

import static com.techchallenge.autorepair.core.domain.base.events.DomainEventRules.require;

import java.time.Instant;
import java.util.UUID;

import com.techchallenge.autorepair.core.domain.base.events.DomainEvent;
import com.techchallenge.autorepair.core.domain.valueobjects.Quantity;

/**
 * Evento "Utilizou peça/insumo em OS" do Event Storming (ADR-0031). O mecânico usou, na
 * execução, a quantidade da peça/insumo que estava reservada para a OS (fluxo 3.1,
 * ADR-0009). A baixa no estoque que ele causa é o {@link StockDeducted}.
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
