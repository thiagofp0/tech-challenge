package com.techchallenge.autorepair.core.domain.events;

import static com.techchallenge.autorepair.core.domain.base.events.DomainEventRules.require;

import java.time.Instant;
import java.util.UUID;

import com.techchallenge.autorepair.core.domain.base.events.DomainEvent;
import com.techchallenge.autorepair.core.domain.valueobjects.Money;

/**
 * Evento "Orçamento gerado" do Event Storming (ADR-0031). O orçamento da OS foi gerado
 * no fim do diagnóstico (fluxo 1.5). Política que reage: "Quando orçamento da OS é
 * gerado, enviar notificação para o email do cliente solicitando aprovação".
 */
public record QuoteGenerated(UUID serviceOrderId, Money totalAmount, Instant occurredAt) implements DomainEvent {

	public QuoteGenerated {
		require(serviceOrderId, "a OS");
		require(totalAmount, "o valor total");
		require(occurredAt, "o momento do fato");
	}

	@Override
	public UUID aggregateId() {
		return serviceOrderId;
	}

}
