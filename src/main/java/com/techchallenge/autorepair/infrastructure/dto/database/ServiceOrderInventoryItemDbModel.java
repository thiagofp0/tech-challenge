package com.techchallenge.autorepair.infrastructure.dto.database;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

import com.techchallenge.autorepair.core.domain.enums.InventoryItemUsageStatus;

/**
 * Linha da tabela {@code service_order_inventory_item}, que guarda o
 * {@code ServiceOrderInventoryItem} do domínio. O preço está em reais: a moeda ainda não
 * é persistida (ADR-0015).
 */
public record ServiceOrderInventoryItemDbModel(UUID id, UUID inventoryItemId, String itemName,
		BigDecimal unitPrice, BigDecimal reservedQuantity, BigDecimal usedQuantity,
		InventoryItemUsageStatus usageStatus, OffsetDateTime addedAt, OffsetDateTime resolvedAt) {
}
