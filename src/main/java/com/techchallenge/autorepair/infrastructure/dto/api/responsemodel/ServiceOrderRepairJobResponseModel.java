package com.techchallenge.autorepair.infrastructure.dto.api.responsemodel;

import java.time.Instant;
import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;

/** Serviço incluído na OS, com o nome e o preço do catálogo no momento da inclusão. */
@Schema(description = "Serviço incluído na OS.")
public record ServiceOrderRepairJobResponseModel(
		@Schema(description = "Identificador do serviço na OS.") UUID id,
		@Schema(description = "Identificador do serviço do catálogo.") UUID repairJobId,
		@Schema(description = "Nome do serviço no momento da inclusão.", example = "Troca de óleo") String name,
		@Schema(description = "Preço do serviço no momento da inclusão.") MoneyResponseModel unitPrice,
		@Schema(example = "1") int quantity,
		@Schema(description = "Preço × quantidade.") MoneyResponseModel totalPrice,
		@Schema(description = "Data e hora da inclusão, em UTC.", example = "2026-12-19T14:00:00Z") Instant addedAt) {
}
