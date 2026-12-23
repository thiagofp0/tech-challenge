package com.techchallenge.autorepair.core.domain.events;

import static com.techchallenge.autorepair.core.domain.base.events.DomainEventRules.require;

import java.time.Instant;
import java.util.UUID;

import com.techchallenge.autorepair.core.domain.base.events.DomainEvent;
import com.techchallenge.autorepair.core.domain.enums.ServiceOrderStatus;

/**
 * Evento "Status da OS alterado para X" do Event Storming (ADR-0006, ADR-0031): uma
 * transição de status, a mesma que fica no histórico da OS (issue #35). O status anterior
 * é nulo na abertura, e o funcionário é nulo quando a transição vem do cliente (reprovação
 * do orçamento). Política que reage: "Quando o serviço é Finalizado, o cliente é
 * notificado por email", para o status {@code FINISHED}.
 */
public record ServiceOrderStatusChanged(UUID serviceOrderId, ServiceOrderStatus fromStatus,
		ServiceOrderStatus toStatus, UUID changedBy, Instant occurredAt) implements DomainEvent {

	public ServiceOrderStatusChanged {
		require(serviceOrderId, "a OS");
		require(toStatus, "o status alcançado");
		require(occurredAt, "o momento do fato");
	}

	@Override
	public UUID aggregateId() {
		return serviceOrderId;
	}

}
