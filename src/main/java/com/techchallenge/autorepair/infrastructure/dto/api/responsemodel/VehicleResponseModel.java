package com.techchallenge.autorepair.infrastructure.dto.api.responsemodel;

import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;

/** Veículo, como aparece na "Tela de veículos do cliente" e nos dados do veículo. */
@Schema(description = "Veículo.")
public record VehicleResponseModel(
		@Schema(description = "Identificador do veículo.") UUID id,
		@Schema(description = "Identificador do cliente dono do veículo.") UUID customerId,
		@Schema(description = "Placa em maiúsculas e sem hífen.", example = "ABC1D23") String licensePlate,
		@Schema(example = "Fiat") String brand,
		@Schema(example = "Argo") String model,
		@Schema(example = "2022") int modelYear) {
}
