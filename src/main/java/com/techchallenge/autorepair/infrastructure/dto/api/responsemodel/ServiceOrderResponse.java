package com.techchallenge.autorepair.infrastructure.dto.api.responsemodel;

import java.time.Instant;
import java.util.UUID;

import com.techchallenge.autorepair.core.domain.enums.ServiceOrderStatus;
import io.swagger.v3.oas.annotations.media.Schema;

/** Ordem de serviço: quem foi atendido, em qual veículo, o status e a abertura. */
@Schema(description = "Ordem de serviço.")
public record ServiceOrderResponse(
		@Schema(description = "Identificador da OS.") UUID id,
		@Schema(description = "Identificador do cliente atendido na OS.") UUID customerId,
		@Schema(description = "Identificador do veículo da OS.") UUID vehicleId,
		@Schema(description = "Status atual da OS.", example = "RECEIVED") ServiceOrderStatus status,
		@Schema(description = "Relato do cliente na abertura.", example = "Barulho ao frear") String notes,
		@Schema(description = "Data e hora da abertura, em UTC.", example = "2026-12-19T13:00:00Z") Instant openedAt) {
}
