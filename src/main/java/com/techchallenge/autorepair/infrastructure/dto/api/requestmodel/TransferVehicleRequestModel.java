package com.techchallenge.autorepair.infrastructure.dto.api.requestmodel;

import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

/** Transferência do veículo para outro cliente ("Transfere o veículo para outro cliente"). */
@Schema(description = "Novo dono do veículo.")
public record TransferVehicleRequestModel(
		@Schema(description = "Identificador do cliente que passa a ser dono do veículo.") @NotNull UUID customerId) {
}
