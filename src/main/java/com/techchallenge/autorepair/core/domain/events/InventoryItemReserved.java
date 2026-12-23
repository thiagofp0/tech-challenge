package com.techchallenge.autorepair.core.domain.events;

import static com.techchallenge.autorepair.core.domain.base.events.DomainEventRules.require;

import java.time.Instant;
import java.util.UUID;

import com.techchallenge.autorepair.core.domain.base.events.DomainEvent;
import com.techchallenge.autorepair.core.domain.valueobjects.Quantity;

/**
 * Evento "Peça adicionada à OS / Reservou peça para OS" do Event Storming (ADR-0031).
 * A quantidade da peça/insumo foi reservada para a OS, sem mudar a quantidade em mãos
 * (fluxos 1.4 e 3.1, ADR-0009).
 */
public record InventoryItemReserved(
		UUID serviceOrderId, UUID inventoryItemId, Quantity quantity, UUID reservedBy, Instant occurredAt)
		implements DomainEvent {

	public InventoryItemReserved {
		require(serviceOrderId, "a OS");
		require(inventoryItemId, "a peça/insumo");
		require(quantity, "a quantidade");
		require(reservedBy, "o funcionário");
		require(occurredAt, "o momento do fato");
	}

	@Override
	public UUID aggregateId() {
		return serviceOrderId;
	}

}
