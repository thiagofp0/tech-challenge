package com.techchallenge.autorepair.core.domain.events;

import static com.techchallenge.autorepair.core.domain.base.events.DomainEventRules.require;

import java.time.Instant;
import java.util.UUID;

import com.techchallenge.autorepair.core.domain.base.events.DomainEvent;

/**
 * Evento "Diagnóstico finalizado" do Event Storming (ADR-0031). O funcionário finalizou
 * o diagnóstico da OS (fluxo 1.5).
 */
public record DiagnosisFinished(UUID serviceOrderId, UUID finishedBy, Instant occurredAt) implements DomainEvent {

	public DiagnosisFinished {
		require(serviceOrderId, "a OS");
		require(finishedBy, "o funcionário");
		require(occurredAt, "o momento do fato");
	}

	@Override
	public UUID aggregateId() {
		return serviceOrderId;
	}

}
