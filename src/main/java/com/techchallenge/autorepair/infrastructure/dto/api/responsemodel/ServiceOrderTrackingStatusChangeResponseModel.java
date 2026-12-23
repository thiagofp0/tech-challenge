package com.techchallenge.autorepair.infrastructure.dto.api.responsemodel;

import java.time.Instant;

import com.techchallenge.autorepair.core.domain.enums.ServiceOrderStatus;
import io.swagger.v3.oas.annotations.media.Schema;

/** Uma transição de status na visão do cliente: sem o funcionário que a executou. */
@Schema(description = "Transição de status da OS, na visão do cliente.")
public record ServiceOrderTrackingStatusChangeResponseModel(
		@Schema(description = "Status anterior; nulo na abertura.", example = "RECEIVED") ServiceOrderStatus fromStatus,
		@Schema(description = "Status alcançado.", example = "IN_DIAGNOSIS") ServiceOrderStatus toStatus,
		@Schema(description = "Data e hora da transição, em UTC.", example = "2026-12-19T14:00:00Z")
		Instant changedAt) {
}
