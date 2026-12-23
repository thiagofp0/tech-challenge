package com.techchallenge.autorepair.infrastructure.dto.database;

import java.time.OffsetDateTime;
import java.util.UUID;

import com.techchallenge.autorepair.core.domain.enums.ServiceOrderStatus;

/**
 * Linha da tabela {@code service_order_status_history}, que guarda o
 * {@code ServiceOrderStatusChange} do domínio.
 */
public record ServiceOrderStatusChangeDbModel(UUID id, ServiceOrderStatus fromStatus, ServiceOrderStatus toStatus,
		OffsetDateTime changedAt, UUID changedBy) {
}
