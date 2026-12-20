package com.techchallenge.autorepair.infrastructure.dto.api.responsemodel;

import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;

/** Serviço do catálogo, como aparece na "Listagem do catálogo de serviços" e nos detalhes do serviço. */
@Schema(description = "Serviço do catálogo.")
public record RepairJobResponseModel(
		@Schema(description = "Identificador do serviço.") UUID id,
		@Schema(example = "Troca de óleo") String name,
		@Schema(example = "Inclui a mão de obra e o descarte do óleo") String description,
		@Schema(description = "Preço de tabela atual.") MoneyResponseModel price,
		@Schema(description = "Se false, o serviço está inativo e não pode ser adicionado a novas OS.",
				example = "true") boolean active) {
}
