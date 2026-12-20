package com.techchallenge.autorepair.infrastructure.dto.api.requestmodel;

import java.math.BigDecimal;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Detalhes de um serviço do catálogo, enviados no cadastro ("Cadastra serviço no
 * catálogo") e na edição ("Altera os detalhes do serviço"). A situação (ativo ou
 * inativo) não entra aqui: o serviço nasce ativo, a exclusão de um serviço já usado o
 * inativa e a reativação tem endpoint próprio.
 */
@Schema(description = "Detalhes de um serviço do catálogo.")
public record RepairJobDetailsRequestModel(
		@Schema(description = "Nome do serviço, único sem diferenciar maiúsculas (contando os inativos).",
				example = "Troca de óleo", maxLength = 120)
		@NotBlank @Size(max = 120) String name,
		@Schema(description = "Detalhes do que o serviço inclui.", example = "Inclui a mão de obra e o descarte do óleo")
		String description,
		@Schema(description = "Preço de tabela, em reais, com até 3 casas decimais. Vale para as próximas OS: as que "
				+ "já têm o serviço guardam o preço do momento em que ele foi adicionado.", example = "150.00")
		@NotNull @DecimalMin("0") @Digits(integer = 7, fraction = 3) BigDecimal price) {
}
