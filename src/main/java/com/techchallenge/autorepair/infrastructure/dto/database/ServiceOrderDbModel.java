package com.techchallenge.autorepair.infrastructure.dto.database;

import java.time.OffsetDateTime;
import java.util.UUID;

import com.techchallenge.autorepair.core.domain.enums.ServiceOrderStatus;

/**
 * Linha da tabela {@code service_order}, a raiz do agregado {@code ServiceOrder}. As
 * entidades internas vêm de {@link ServiceOrderRepairJobDbModel},
 * {@link ServiceOrderInventoryItemDbModel} e {@link QuoteDbModel}.
 */
public record ServiceOrderDbModel(UUID id, UUID customerId, UUID vehicleId, UUID mechanicId,
		ServiceOrderStatus status, String notes, OffsetDateTime openedAt, OffsetDateTime diagnosisStartedAt,
		OffsetDateTime diagnosisFinishedAt, OffsetDateTime executionStartedAt, OffsetDateTime executionFinishedAt,
		OffsetDateTime finishedAt, OffsetDateTime deliveredAt, long version) {
}
