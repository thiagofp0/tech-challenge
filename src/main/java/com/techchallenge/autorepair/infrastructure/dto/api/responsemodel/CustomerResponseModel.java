package com.techchallenge.autorepair.infrastructure.dto.api.responsemodel;

import java.util.UUID;

import com.techchallenge.autorepair.core.domain.enums.DocumentType;
import io.swagger.v3.oas.annotations.media.Schema;

/** Cliente, como aparece na "Tela de listagem de clientes" e nos dados do cliente. */
@Schema(description = "Cliente.")
public record CustomerResponseModel(
		@Schema(description = "Identificador do cliente.") UUID id,
		@Schema(example = "Maria da Silva") String name,
		@Schema(example = "CPF") DocumentType documentType,
		@Schema(description = "Número do documento, sem pontos, barra ou traço.", example = "52998224725")
		String documentNumber,
		@Schema(example = "maria@exemplo.com") String email,
		@Schema(description = "Telefone, só com os dígitos.", example = "11987654321") String phone) {
}
