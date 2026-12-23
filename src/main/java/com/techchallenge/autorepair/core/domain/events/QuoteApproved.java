package com.techchallenge.autorepair.core.domain.events;

import static com.techchallenge.autorepair.core.domain.base.events.DomainEventRules.require;

import java.time.Instant;
import java.util.UUID;

import com.techchallenge.autorepair.core.domain.base.events.DomainEvent;

/**
 * Evento "Orçamento aprovado" do Event Storming (ADR-0031). O cliente aprovou o
 * orçamento pelo link de decisão (fluxo 1.6, ADR-0010).
 */
public record QuoteApproved(UUID serviceOrderId, Instant occurredAt) implements DomainEvent {

	public QuoteApproved {
		require(serviceOrderId, "a OS");
		require(occurredAt, "o momento do fato");
	}

	@Override
	public UUID aggregateId() {
		return serviceOrderId;
	}

}
