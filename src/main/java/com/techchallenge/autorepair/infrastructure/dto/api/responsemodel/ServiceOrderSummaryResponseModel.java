package com.techchallenge.autorepair.infrastructure.dto.api.responsemodel;

import java.time.Instant;
import java.util.UUID;

import com.techchallenge.autorepair.core.domain.enums.ServiceOrderStatus;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Uma OS na listagem (issue #36): o resumo para escolher qual abrir. Os itens, o
 * orçamento completo e o histórico de status ficam no detalhe da OS.
 */
@Schema(description = "Resumo de uma ordem de serviço na listagem.")
public record ServiceOrderSummaryResponseModel(
		@Schema(description = "Identificador da OS.") UUID id,
		@Schema(description = "Status atual da OS.", example = "RECEIVED") ServiceOrderStatus status,
		@Schema(description = "Identificador do cliente atendido na OS.") UUID customerId,
		@Schema(description = "Nome atual do cliente atendido na OS.", example = "Maria Silva") String customerName,
		@Schema(description = "Identificador do veículo da OS.") UUID vehicleId,
		@Schema(description = "Placa atual do veículo, maiúscula e sem hífen.", example = "ABC1D23")
		String licensePlate,
		@Schema(description = "Identificador do mecânico responsável; nulo antes do início do diagnóstico.")
		UUID mechanicId,
		@Schema(description = "Data e hora da abertura, em UTC.", example = "2026-12-19T13:00:00Z") Instant openedAt,
		@Schema(description = "Total do orçamento; nulo antes do fim do diagnóstico.")
		MoneyResponseModel quoteTotalAmount) {
}
