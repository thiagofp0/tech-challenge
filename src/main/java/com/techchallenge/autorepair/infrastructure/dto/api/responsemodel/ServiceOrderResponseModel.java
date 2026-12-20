package com.techchallenge.autorepair.infrastructure.dto.api.responsemodel;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import com.techchallenge.autorepair.core.domain.enums.ServiceOrderStatus;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Ordem de serviço: quem foi atendido, em qual veículo, o status, a abertura, o
 * diagnóstico, os serviços incluídos, separados entre solicitados e não solicitados
 * pelo cliente, as peças/insumos e o orçamento.
 */
@Schema(description = "Ordem de serviço.")
public record ServiceOrderResponseModel(
		@Schema(description = "Identificador da OS.") UUID id,
		@Schema(description = "Identificador do cliente atendido na OS.") UUID customerId,
		@Schema(description = "Identificador do veículo da OS.") UUID vehicleId,
		@Schema(description = "Identificador do mecânico responsável; nulo antes do início do diagnóstico.")
		UUID mechanicId,
		@Schema(description = "Status atual da OS.", example = "RECEIVED") ServiceOrderStatus status,
		@Schema(description = "Relato do cliente na abertura.", example = "Barulho ao frear") String notes,
		@Schema(description = "Data e hora da abertura, em UTC.", example = "2026-12-19T13:00:00Z") Instant openedAt,
		@Schema(description = "Data e hora do início do diagnóstico, em UTC; nula numa OS recebida.",
				example = "2026-12-19T14:00:00Z") Instant diagnosisStartedAt,
		@Schema(description = "Data e hora do fim do diagnóstico, em UTC; nula até o diagnóstico ser finalizado.",
				example = "2026-12-19T15:00:00Z") Instant diagnosisFinishedAt,
		@Schema(description = "Serviços que o cliente pediu.") List<ServiceOrderRepairJobResponseModel> requestedRepairJobs,
		@Schema(description = "Serviços que o mecânico encontrou como necessários, sem o cliente ter pedido.")
		List<ServiceOrderRepairJobResponseModel> unrequestedRepairJobs,
		@Schema(description = "Peças e insumos reservados ou usados na OS.")
		List<ServiceOrderInventoryItemResponseModel> inventoryItems,
		@Schema(description = "Orçamento gerado no fim do diagnóstico; nulo antes dele.") QuoteResponseModel quote) {
}
