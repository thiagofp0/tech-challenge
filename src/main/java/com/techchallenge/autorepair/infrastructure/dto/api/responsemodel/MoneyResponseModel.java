package com.techchallenge.autorepair.infrastructure.dto.api.responsemodel;

import java.math.BigDecimal;

import io.swagger.v3.oas.annotations.media.Schema;

/** Valor monetário com a moeda (ADR-0015). */
@Schema(description = "Valor monetário.")
public record MoneyResponseModel(
		@Schema(description = "Valor, com 3 casas decimais.", example = "39.900") BigDecimal amount,
		@Schema(description = "Código ISO 4217 da moeda.", example = "BRL") String currency) {
}
