package com.techchallenge.autorepair.infrastructure.dto.api.requestmodel;

import com.techchallenge.autorepair.core.domain.enums.DocumentType;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Consulta de status pelo cliente ("Consulta pelo status da OS realizada na API",
 * ADR-0007): o documento e a placa vão no corpo, e não na URL, para o CPF/CNPJ não ficar
 * nos logs de acesso. Aqui só se confere presença e tamanho (400); o CPF/CNPJ e a placa
 * são validados pelos value objects do domínio (422), com as regras do cadastro.
 */
@Schema(description = "Documento do cliente e placa do veículo, que juntos identificam o cliente.")
public record ServiceOrderStatusQueryRequestModel(
		@Schema(description = "CPF para pessoa física, CNPJ para pessoa jurídica.", example = "CPF")
		@NotNull DocumentType documentType,
		@Schema(description = "Número do documento do cliente, com ou sem pontos, barra e traço.",
				example = "529.982.247-25", maxLength = 18)
		@NotBlank @Size(max = 18) String documentNumber,
		@Schema(description = "Placa do veículo do cliente, com ou sem hífen.", example = "ABC1D23", maxLength = 8)
		@NotBlank @Size(max = 8) String licensePlate) {
}
