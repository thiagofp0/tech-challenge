package com.techchallenge.autorepair.core.domain.events;

import static com.techchallenge.autorepair.core.domain.base.events.DomainEventRules.require;

import java.time.Instant;
import java.util.UUID;

import com.techchallenge.autorepair.core.domain.base.events.DomainEvent;

/**
 * Evento "Serviço não solicitado adicionado à OS" do Event Storming (ADR-0031). Um
 * serviço do catálogo que o mecânico encontrou como necessário entrou na OS (fluxo
 * 1.4).
 */
public record UnrequestedRepairJobAdded(
		UUID serviceOrderId, UUID repairJobId, int quantity, UUID addedBy, Instant occurredAt)
		implements DomainEvent {

	public UnrequestedRepairJobAdded {
		require(serviceOrderId, "a OS");
		require(repairJobId, "o serviço");
		require(addedBy, "o funcionário");
		require(occurredAt, "o momento do fato");
	}

	@Override
	public UUID aggregateId() {
		return serviceOrderId;
	}

}
