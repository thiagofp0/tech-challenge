package com.techchallenge.autorepair.infrastructure.dto.api.responsemodel;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import com.techchallenge.autorepair.core.domain.enums.ServiceOrderStatus;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Ordem de serviço: quem foi atendido, em qual veículo, o status, a abertura, o
 * diagnóstico, os serviços incluídos, separados entre solicitados e não solicitados
 * pelo cliente, as peças/insumos, o orçamento e o histórico de status.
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
		@Schema(description = "Data e hora do início da execução, em UTC; nula até a execução começar e numa OS "
				+ "com o orçamento reprovado.", example = "2026-12-20T09:00:00Z") Instant executionStartedAt,
		@Schema(description = "Data e hora do fim da execução, em UTC; nula até a execução terminar e numa OS com o "
				+ "orçamento reprovado.", example = "2026-12-20T12:00:00Z") Instant executionFinishedAt,
		@Schema(description = "Data e hora da finalização da OS (FINISHED), em UTC, pelo serviço concluído ou pelo "
				+ "orçamento reprovado; nula antes dela.", example = "2026-12-20T12:00:00Z") Instant finishedAt,
		@Schema(description = "Data e hora da entrega do veículo ao cliente (DELIVERED), em UTC; nula antes dela.",
				example = "2026-12-20T17:00:00Z") Instant deliveredAt,
		@Schema(description = "Serviços que o cliente pediu.") List<ServiceOrderRepairJobResponseModel> requestedRepairJobs,
		@Schema(description = "Serviços que o mecânico encontrou como necessários, sem o cliente ter pedido.")
		List<ServiceOrderRepairJobResponseModel> unrequestedRepairJobs,
		@Schema(description = "Peças e insumos reservados ou usados na OS.")
		List<ServiceOrderInventoryItemResponseModel> inventoryItems,
		@Schema(description = "Orçamento gerado no fim do diagnóstico; nulo antes dele.") QuoteResponseModel quote,
		@Schema(description = "Histórico de status, da abertura até o status atual, na ordem do fluxo: uma "
				+ "transição por status alcançado.") List<ServiceOrderStatusChangeResponseModel> statusHistory) {
}
