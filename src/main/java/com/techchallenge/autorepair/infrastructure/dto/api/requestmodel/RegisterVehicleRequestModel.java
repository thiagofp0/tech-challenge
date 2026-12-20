package com.techchallenge.autorepair.infrastructure.dto.api.requestmodel;

import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Cadastro de um veículo ("Finaliza cadastro do veículo"): o cliente dono e os dados do
 * veículo. Aqui só se confere presença e tamanho (400); a placa e o ano do modelo são
 * validados pelos value objects do domínio (422).
 */
@Schema(description = "Veículo a cadastrar.")
public record RegisterVehicleRequestModel(
		@Schema(description = "Identificador do cliente dono do veículo.") @NotNull UUID customerId,
		@Schema(description = "Placa no padrão antigo ou Mercosul, com ou sem hífen. Única no sistema.",
				example = "ABC1D23", maxLength = 8)
		@NotBlank @Size(max = 8) String licensePlate,
		@Schema(example = "Fiat", maxLength = 50) @NotBlank @Size(max = 50) String brand,
		@Schema(example = "Argo", maxLength = 80) @NotBlank @Size(max = 80) String model,
		@Schema(description = "Ano do modelo, de 1900 até o ano seguinte ao atual.", example = "2022")
		@NotNull Integer modelYear) {
}
