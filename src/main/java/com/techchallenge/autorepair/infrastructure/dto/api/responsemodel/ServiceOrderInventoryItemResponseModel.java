package com.techchallenge.autorepair.infrastructure.dto.api.responsemodel;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import com.techchallenge.autorepair.core.domain.enums.InventoryItemUsageStatus;
import io.swagger.v3.oas.annotations.media.Schema;

/** Peça ou insumo incluído na OS, com o nome e o preço do estoque no momento da reserva. */
@Schema(description = "Peça ou insumo incluído na OS.")
public record ServiceOrderInventoryItemResponseModel(
		@Schema(description = "Identificador da peça/insumo na OS.") UUID id,
		@Schema(description = "Identificador da peça ou insumo no estoque.") UUID inventoryItemId,
		@Schema(description = "Nome no momento da reserva.", example = "Óleo 5W30") String name,
		@Schema(description = "Preço unitário no momento da reserva.") MoneyResponseModel unitPrice,
		@Schema(description = "Quantidade reservada para a OS.", example = "4.500") BigDecimal reservedQuantity,
		@Schema(description = "Quantidade de fato usada; nula até a peça/insumo ser utilizada.") BigDecimal usedQuantity,
		@Schema(description = "Situação: RESERVED, USED ou RELEASED.", example = "RESERVED")
		InventoryItemUsageStatus usageStatus,
		@Schema(description = "Preço unitário × quantidade reservada.") MoneyResponseModel reservedTotalPrice,
		@Schema(description = "Data e hora da reserva, em UTC.", example = "2026-12-19T14:00:00Z") Instant addedAt,
		@Schema(description = "Data e hora da utilização ou liberação, em UTC; nula enquanto reservada.")
		Instant resolvedAt) {
}
