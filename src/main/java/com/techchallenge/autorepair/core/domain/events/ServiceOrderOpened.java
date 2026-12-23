package com.techchallenge.autorepair.core.domain.events;

import static com.techchallenge.autorepair.core.domain.base.events.DomainEventRules.require;

import java.time.Instant;
import java.util.UUID;

import com.techchallenge.autorepair.core.domain.base.events.DomainEvent;

/**
 * Evento "OS foi iniciada" do Event Storming (ADR-0031). O atendente abriu a OS para o
 * cliente e o veículo identificados (fluxo 1.3).
 */
public record ServiceOrderOpened(
		UUID serviceOrderId, UUID customerId, UUID vehicleId, UUID openedBy, Instant occurredAt)
		implements DomainEvent {

	public ServiceOrderOpened {
		require(serviceOrderId, "a OS");
		require(customerId, "o cliente");
		require(vehicleId, "o veículo");
		require(openedBy, "o funcionário");
		require(occurredAt, "o momento do fato");
	}

	@Override
	public UUID aggregateId() {
		return serviceOrderId;
	}

}
