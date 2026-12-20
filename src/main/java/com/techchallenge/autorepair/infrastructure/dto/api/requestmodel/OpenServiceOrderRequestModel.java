package com.techchallenge.autorepair.infrastructure.dto.api.requestmodel;

import com.techchallenge.autorepair.core.domain.enums.DocumentType;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Abertura de uma OS ("Inicializa ordem de serviço"): o cliente identificado pelo
 * documento, o veículo pela placa e o relato do cliente. Aqui só se confere presença e
 * tamanho (400); o CPF/CNPJ e a placa são validados pelos value objects do domínio (422).
 */
@Schema(description = "OS a abrir.")
public record OpenServiceOrderRequestModel(
		@Schema(description = "CPF para pessoa física, CNPJ para pessoa jurídica.", example = "CPF")
		@NotNull DocumentType documentType,
		@Schema(description = "Número do documento do cliente, com ou sem pontos, barra e traço.",
				example = "529.982.247-25", maxLength = 18)
		@NotBlank @Size(max = 18) String documentNumber,
		@Schema(description = "Placa de um veículo do cliente, com ou sem hífen.", example = "ABC1D23", maxLength = 8)
		@NotBlank @Size(max = 8) String licensePlate,
		@Schema(description = "Relato do cliente na abertura (opcional).", example = "Barulho ao frear",
				maxLength = 2000)
		@Size(max = 2000) String notes) {
}
