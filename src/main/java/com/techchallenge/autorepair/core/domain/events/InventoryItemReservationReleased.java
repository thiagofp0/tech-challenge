package com.techchallenge.autorepair.core.domain.events;

import static com.techchallenge.autorepair.core.domain.base.events.DomainEventRules.require;

import java.time.Instant;
import java.util.UUID;

import com.techchallenge.autorepair.core.domain.base.events.DomainEvent;
import com.techchallenge.autorepair.core.domain.valueobjects.Quantity;

/**
 * Evento "Abdicou da reserva da peça/insumo" do Event Storming (ADR-0031). A reserva da
 * peça/insumo na OS foi liberada e a quantidade voltou a ficar disponível, sem mudar a
 * quantidade em mãos: na reprovação do orçamento (ADR-0027), quando o mecânico não utiliza
 * a peça/insumo ou utiliza menos que o reservado (a sobra, ADR-0009), ou no fim da
 * execução, para o que não foi usado (ADR-0028).
 */
public record InventoryItemReservationReleased(
		UUID serviceOrderId, UUID inventoryItemId, Quantity quantity, Instant occurredAt)
		implements DomainEvent {

	public InventoryItemReservationReleased {
		require(serviceOrderId, "a OS");
		require(inventoryItemId, "a peça/insumo");
		require(quantity, "a quantidade");
		require(occurredAt, "o momento do fato");
	}

	@Override
	public UUID aggregateId() {
		return serviceOrderId;
	}

}
