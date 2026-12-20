package com.techchallenge.autorepair.infrastructure.dto.api.requestmodel;

import java.math.BigDecimal;
import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;

/** Peça ou insumo do estoque a reservar para a OS: "Adiciona peça/insumo à OS". */
@Schema(description = "Peça ou insumo a reservar para a OS.")
public record AddInventoryItemRequestModel(
		@Schema(description = "Identificador da peça ou insumo no estoque.") @NotNull UUID inventoryItemId,
		@Schema(description = "Quantidade a reservar, na unidade de medida do item, maior que zero e com até 3 casas "
				+ "decimais. Inteira quando a unidade é UNIT.", example = "4.5")
		@NotNull @DecimalMin(value = "0", inclusive = false) @Digits(integer = 7, fraction = 3)
		BigDecimal quantity) {
}
