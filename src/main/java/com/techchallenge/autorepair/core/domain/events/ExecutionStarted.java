package com.techchallenge.autorepair.core.domain.events;

import static com.techchallenge.autorepair.core.domain.base.events.DomainEventRules.require;

import java.time.Instant;
import java.util.UUID;

import com.techchallenge.autorepair.core.domain.base.events.DomainEvent;

/**
 * Evento "Serviço iniciado no sistema" do Event Storming (ADR-0031). O funcionário
 * iniciou a execução da OS com o orçamento aprovado (fluxo 1.7).
 */
public record ExecutionStarted(UUID serviceOrderId, UUID startedBy, Instant occurredAt) implements DomainEvent {

	public ExecutionStarted {
		require(serviceOrderId, "a OS");
		require(startedBy, "o funcionário");
		require(occurredAt, "o momento do fato");
	}

	@Override
	public UUID aggregateId() {
		return serviceOrderId;
	}

}
