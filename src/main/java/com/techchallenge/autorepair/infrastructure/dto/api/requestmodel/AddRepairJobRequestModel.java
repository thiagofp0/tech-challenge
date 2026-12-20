package com.techchallenge.autorepair.infrastructure.dto.api.requestmodel;

import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

/**
 * Serviço do catálogo a adicionar à OS, como solicitado ou não solicitado pelo cliente
 * (o endpoint diz qual dos dois).
 */
@Schema(description = "Serviço do catálogo a adicionar à OS.")
public record AddRepairJobRequestModel(
		@Schema(description = "Identificador do serviço do catálogo.") @NotNull UUID repairJobId,
		@Schema(description = "Quantidade do serviço, maior que zero. Se ausente, vale 1.", example = "1")
		@Positive Integer quantity) {
}
