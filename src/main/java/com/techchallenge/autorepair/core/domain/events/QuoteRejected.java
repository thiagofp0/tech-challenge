package com.techchallenge.autorepair.core.domain.events;

import static com.techchallenge.autorepair.core.domain.base.events.DomainEventRules.require;

import java.time.Instant;
import java.util.UUID;

import com.techchallenge.autorepair.core.domain.base.events.DomainEvent;

/**
 * Evento "Orçamento reprovado" do Event Storming (ADR-0031). O cliente reprovou o
 * orçamento pelo link de decisão (fluxo 1.6, ADR-0027).
 */
public record QuoteRejected(UUID serviceOrderId, Instant occurredAt) implements DomainEvent {

	public QuoteRejected {
		require(serviceOrderId, "a OS");
		require(occurredAt, "o momento do fato");
	}

	@Override
	public UUID aggregateId() {
		return serviceOrderId;
	}

}
