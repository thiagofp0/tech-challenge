package com.techchallenge.autorepair.infrastructure.dto.api.requestmodel;

import com.techchallenge.autorepair.core.domain.enums.DocumentType;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Dados de um cliente, enviados no cadastro ("Finaliza cadastro do cliente") e na edição
 * ("Altera os dados do cliente"). Aqui só se confere presença e tamanho (400); o CPF/CNPJ,
 * o e-mail e o telefone são validados pelos value objects do domínio (422).
 */
@Schema(description = "Dados de um cliente.")
public record CustomerDetailsRequestModel(
		@Schema(description = "Nome completo (pessoa física) ou razão social (pessoa jurídica).",
				example = "Maria da Silva", maxLength = 150)
		@NotBlank @Size(max = 150) String name,
		@Schema(description = "CPF para pessoa física, CNPJ para pessoa jurídica.", example = "CPF")
		@NotNull DocumentType documentType,
		@Schema(description = "Número do documento, com ou sem pontos, barra e traço. Os dígitos verificadores são "
				+ "conferidos; o CNPJ pode ser alfanumérico. Não pode ser de outro cliente.",
				example = "529.982.247-25", maxLength = 18)
		@NotBlank @Size(max = 18) String documentNumber,
		@Schema(description = "E-mail que recebe o orçamento e o aviso de serviço finalizado.",
				example = "maria@exemplo.com", maxLength = 254)
		@NotBlank @Size(max = 254) String email,
		@Schema(description = "Telefone com DDD, fixo ou celular, com ou sem +55.", example = "(11) 98765-4321",
				maxLength = 20)
		@NotBlank @Size(max = 20) String phone) {
}
