package com.techchallenge.autorepair.core.domain.events;

import static com.techchallenge.autorepair.core.domain.base.events.DomainEventRules.require;

import java.time.Instant;
import java.util.UUID;

import com.techchallenge.autorepair.core.domain.base.events.DomainEvent;

/**
 * Evento "Serviço finalizado" do Event Storming (ADR-0031). O funcionário finalizou a
 * execução da OS (fluxo 1.7).
 */
public record ExecutionFinished(UUID serviceOrderId, UUID finishedBy, Instant occurredAt) implements DomainEvent {

	public ExecutionFinished {
		require(serviceOrderId, "a OS");
		require(finishedBy, "o funcionário");
		require(occurredAt, "o momento do fato");
	}

	@Override
	public UUID aggregateId() {
		return serviceOrderId;
	}

}
