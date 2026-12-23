package com.techchallenge.autorepair.core.domain.events;

import static com.techchallenge.autorepair.core.domain.base.events.DomainEventRules.require;

import java.time.Instant;
import java.util.UUID;

import com.techchallenge.autorepair.core.domain.base.events.DomainEvent;

/**
 * Evento "Veículo sinalizado como entregue" do Event Storming (ADR-0031). O atendente
 * registrou a entrega do veículo ao cliente (fluxo 1.9).
 */
public record VehicleDelivered(UUID serviceOrderId, UUID deliveredBy, Instant occurredAt) implements DomainEvent {

	public VehicleDelivered {
		require(serviceOrderId, "a OS");
		require(deliveredBy, "o funcionário");
		require(occurredAt, "o momento do fato");
	}

	@Override
	public UUID aggregateId() {
		return serviceOrderId;
	}

}
