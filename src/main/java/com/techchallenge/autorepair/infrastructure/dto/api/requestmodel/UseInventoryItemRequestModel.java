package com.techchallenge.autorepair.infrastructure.dto.api.requestmodel;

import java.math.BigDecimal;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;

/** Quantidade usada de uma peça ou insumo reservado para a OS: "Utiliza peça/insumo na OS". */
@Schema(description = "Uso de uma peça ou insumo reservado para a OS.")
public record UseInventoryItemRequestModel(
		@Schema(description = "Quantidade de fato usada, na unidade de medida do item, maior que zero, com até 3 "
				+ "casas decimais e no máximo a reservada para a OS. Inteira quando a unidade é UNIT.", example = "4.0")
		@NotNull @DecimalMin(value = "0", inclusive = false) @Digits(integer = 7, fraction = 3)
		BigDecimal usedQuantity) {
}
