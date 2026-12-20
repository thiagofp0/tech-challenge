package com.techchallenge.autorepair.infrastructure.dto.api.responsemodel;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Resposta de "Finaliza o serviço no veículo": a OS finalizada e se o aviso de OS
 * finalizada foi aceito pelo provedor de e-mail (ADR-0026).
 */
@Schema(description = "Execução finalizada: a OS finalizada e o envio do aviso ao cliente.")
public record FinishExecutionResponseModel(
		@Schema(description = "OS finalizada, com as reservas não utilizadas liberadas.")
		ServiceOrderResponseModel serviceOrder,
		@Schema(description = "O e-mail avisando o cliente de que o veículo pode ser retirado foi aceito pelo "
				+ "provedor. Falso se o envio falhou: a OS continua finalizada.", example = "true")
		boolean finishedOrderEmailSent) {
}
