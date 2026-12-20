package com.techchallenge.autorepair.infrastructure.dto.api.requestmodel;

import java.math.BigDecimal;

import com.techchallenge.autorepair.core.domain.enums.InventoryItemType;
import com.techchallenge.autorepair.core.domain.enums.UnitOfMeasure;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Detalhes de uma peça/insumo, enviados no cadastro ("Cadastrar nova peça/insumo") e na
 * edição ("Altera os detalhes da peça/insumo"). As quantidades não entram aqui: o item
 * nasce sem estoque, e as unidades entram pela entrada de estoque.
 */
@Schema(description = "Detalhes de uma peça ou insumo.")
public record InventoryItemDetailsRequestModel(
		@Schema(description = "Nome do item, único sem diferenciar maiúsculas.", example = "Filtro de óleo",
				maxLength = 120)
		@NotBlank @Size(max = 120) String name,
		@Schema(description = "Detalhes como especificação, compatibilidade ou fabricante.",
				example = "Compatível com motores 1.0 e 1.3")
		String description,
		@Schema(description = "PART para peça, SUPPLY para insumo.", example = "PART")
		@NotNull InventoryItemType type,
		@Schema(description = "Unidade em que o item é controlado. Com UNIT, as quantidades são inteiras. "
				+ "Só pode mudar quando o item não tem quantidade em mãos nem reservada.", example = "UNIT")
		@NotNull UnitOfMeasure unitOfMeasure,
		@Schema(description = "Preço por unidade de medida, em reais, com até 3 casas decimais.", example = "39.90")
		@NotNull @DecimalMin("0") @Digits(integer = 7, fraction = 3) BigDecimal unitPrice) {
}
