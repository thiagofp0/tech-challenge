package com.techchallenge.autorepair.infrastructure.dto.api.responsemodel;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import com.techchallenge.autorepair.core.domain.enums.ServiceOrderStatus;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Andamento de uma OS na visão do cliente ("Status das OS do Veículo", ADR-0007): o
 * status atual, as datas de cada etapa, o orçamento e o histórico de status. Não traz
 * nada interno da oficina (ids de funcionários, relato, linhas da OS).
 */
@Schema(description = "Andamento de uma ordem de serviço, na visão do cliente.")
public record ServiceOrderTrackingResponseModel(
		@Schema(description = "Identificador da OS.") UUID id,
		@Schema(description = "Status atual da OS.", example = "IN_PROGRESS") ServiceOrderStatus status,
		@Schema(description = "Status atual da OS, por extenso.", example = "Em execução") String statusDescription,
		@Schema(description = "Data e hora da abertura, em UTC.", example = "2026-12-19T13:00:00Z") Instant openedAt,
		@Schema(description = "Data e hora do início do diagnóstico, em UTC; nula antes dele.")
		Instant diagnosisStartedAt,
		@Schema(description = "Data e hora do fim do diagnóstico, em UTC; nula antes dele.")
		Instant diagnosisFinishedAt,
		@Schema(description = "Data e hora do início da execução, em UTC; nula antes dela e com o orçamento "
				+ "reprovado.") Instant executionStartedAt,
		@Schema(description = "Data e hora do fim da execução, em UTC; nula antes dela e com o orçamento reprovado.")
		Instant executionFinishedAt,
		@Schema(description = "Data e hora da finalização da OS, em UTC; nula antes dela.") Instant finishedAt,
		@Schema(description = "Data e hora da entrega do veículo, em UTC; nula antes dela.") Instant deliveredAt,
		@Schema(description = "Orçamento gerado no fim do diagnóstico, com a decisão do cliente; nulo antes dele.")
		QuoteResponseModel quote,
		@Schema(description = "Histórico de status, da abertura até o status atual.")
		List<ServiceOrderTrackingStatusChangeResponseModel> statusHistory) {
}
