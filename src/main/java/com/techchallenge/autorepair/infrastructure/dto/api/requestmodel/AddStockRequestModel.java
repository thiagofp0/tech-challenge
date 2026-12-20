package com.techchallenge.autorepair.infrastructure.dto.api.requestmodel;

import java.math.BigDecimal;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;

/** Entrada de estoque: "Adicionar mais exemplares do item no estoque". */
@Schema(description = "Quantidade que entra no estoque do item.")
public record AddStockRequestModel(
		@Schema(description = "Quantidade na unidade de medida do item, maior que zero e com até 3 casas "
				+ "decimais. Inteira quando a unidade é UNIT.", example = "10")
		@NotNull @DecimalMin(value = "0", inclusive = false) @Digits(integer = 7, fraction = 3)
		BigDecimal quantity) {
}
