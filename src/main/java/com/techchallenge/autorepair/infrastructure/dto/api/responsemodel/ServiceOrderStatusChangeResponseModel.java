package com.techchallenge.autorepair.infrastructure.dto.api.responsemodel;

import java.time.Instant;
import java.util.UUID;

import com.techchallenge.autorepair.core.domain.enums.ServiceOrderStatus;
import io.swagger.v3.oas.annotations.media.Schema;

/** Uma transição do histórico de status da OS: de qual status, para qual, quando e por quem. */
@Schema(description = "Transição do histórico de status da OS.")
public record ServiceOrderStatusChangeResponseModel(
		@Schema(description = "Status anterior; nulo na abertura da OS.", example = "IN_DIAGNOSIS")
		ServiceOrderStatus fromStatus,
		@Schema(description = "Status novo.", example = "AWAITING_APPROVAL") ServiceOrderStatus toStatus,
		@Schema(description = "Data e hora da transição, em UTC.", example = "2026-12-19T15:00:00Z") Instant changedAt,
		@Schema(description = "Identificador do funcionário que executou o comando; nulo quando a mudança veio do "
				+ "cliente (reprovação do orçamento pelo link do e-mail).") UUID changedBy) {
}
