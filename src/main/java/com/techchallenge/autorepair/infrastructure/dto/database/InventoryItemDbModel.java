package com.techchallenge.autorepair.infrastructure.dto.database;

import java.math.BigDecimal;
import java.util.UUID;

import com.techchallenge.autorepair.core.domain.enums.InventoryItemType;
import com.techchallenge.autorepair.core.domain.enums.UnitOfMeasure;

/**
 * Linha da tabela {@code inventory_item}, que guarda o {@code InventoryItem} do domínio.
 * O preço está em reais: a moeda ainda não é persistida (ADR-0015).
 */
public record InventoryItemDbModel(UUID id, String name, String description, InventoryItemType type,
		UnitOfMeasure unitOfMeasure, BigDecimal unitPrice, BigDecimal onHandQuantity, BigDecimal reservedQuantity,
		long version) {
}
