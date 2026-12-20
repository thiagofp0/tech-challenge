package com.techchallenge.autorepair.infrastructure.dto.api.responsemodel;

import java.util.List;

import io.swagger.v3.oas.annotations.media.Schema;

/** Uma página de uma listagem (ADR-0018). */
@Schema(description = "Página de uma listagem.")
public record PageResponseModel<T>(
		@Schema(description = "Itens desta página.") List<T> items,
		@Schema(description = "Número da página, a partir de 0.", example = "0") int page,
		@Schema(description = "Tamanho pedido da página.", example = "20") int size,
		@Schema(description = "Total de itens em todas as páginas.", example = "42") long totalItems,
		@Schema(description = "Total de páginas.", example = "3") int totalPages) {
}
