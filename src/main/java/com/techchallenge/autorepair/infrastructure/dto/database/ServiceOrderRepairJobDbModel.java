package com.techchallenge.autorepair.infrastructure.dto.database;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * Linha da tabela {@code service_order_service}, que guarda o
 * {@code ServiceOrderRepairJob} do domínio. O preço está em reais: a moeda ainda não é
 * persistida (ADR-0015).
 */
public record ServiceOrderRepairJobDbModel(UUID id, UUID repairJobId, String serviceName, BigDecimal unitPrice,
		int quantity, boolean requestedByCustomer, OffsetDateTime addedAt) {
}
