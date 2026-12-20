package com.techchallenge.autorepair.infrastructure.dto.api.requestmodel;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Dados de um veículo, enviados na edição ("Altera os dados do veículo"). Aqui só se
 * confere presença e tamanho (400); a placa e o ano do modelo são validados pelos value
 * objects do domínio (422).
 */
@Schema(description = "Dados de um veículo.")
public record VehicleDetailsRequestModel(
		@Schema(description = "Placa no padrão antigo ou Mercosul, com ou sem hífen. Não pode ser de outro veículo.",
				example = "ABC1D23", maxLength = 8)
		@NotBlank @Size(max = 8) String licensePlate,
		@Schema(example = "Fiat", maxLength = 50) @NotBlank @Size(max = 50) String brand,
		@Schema(example = "Argo", maxLength = 80) @NotBlank @Size(max = 80) String model,
		@Schema(description = "Ano do modelo, de 1900 até o ano seguinte ao atual.", example = "2022")
		@NotNull Integer modelYear) {
}
