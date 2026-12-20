package com.techchallenge.autorepair.infrastructure.dto.api.responsemodel;

import java.time.Instant;

import com.techchallenge.autorepair.core.domain.enums.QuoteStatus;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Orçamento da OS, gerado ao fim do diagnóstico com os preços das linhas no momento da
 * inclusão (ADR-0025), e a decisão do cliente.
 */
@Schema(description = "Orçamento da OS.")
public record QuoteResponseModel(
		@Schema(description = "Soma de preço × quantidade dos serviços da OS.") MoneyResponseModel servicesTotal,
		@Schema(description = "Soma de preço × quantidade reservada das peças/insumos da OS.")
		MoneyResponseModel partsTotal,
		@Schema(description = "Valor total: serviços + peças/insumos.") MoneyResponseModel totalAmount,
		@Schema(description = "Situação: PENDING (aguardando o cliente), APPROVED ou REJECTED.", example = "PENDING")
		QuoteStatus status,
		@Schema(description = "Data e hora da geração (fim do diagnóstico), em UTC.",
				example = "2026-12-19T15:00:00Z") Instant generatedAt,
		@Schema(description = "Data e hora da decisão do cliente, em UTC; nula enquanto pendente.")
		Instant decidedAt) {
}
