package com.techchallenge.autorepair.infrastructure.dto.api.responsemodel;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Resposta de "Finaliza o diagnóstico no sistema": a OS aguardando aprovação, com o
 * orçamento, e se o e-mail do orçamento foi aceito pelo provedor (ADR-0026).
 */
@Schema(description = "Diagnóstico finalizado: a OS com o orçamento e o envio do e-mail ao cliente.")
public record FinishDiagnosisResponseModel(
		@Schema(description = "OS aguardando a aprovação do orçamento.") ServiceOrderResponseModel serviceOrder,
		@Schema(description = "O e-mail com o orçamento e os links de aprovar e reprovar foi aceito pelo provedor. "
				+ "Falso se o envio falhou: o diagnóstico continua finalizado.", example = "true")
		boolean quoteEmailSent) {
}
