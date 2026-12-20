package com.techchallenge.autorepair.infrastructure.dto.api.responsemodel;

import java.math.BigDecimal;
import java.util.UUID;

import com.techchallenge.autorepair.core.domain.enums.InventoryItemType;
import com.techchallenge.autorepair.core.domain.enums.UnitOfMeasure;
import io.swagger.v3.oas.annotations.media.Schema;

/** Peça ou insumo, como aparece na "Listagem de peças cadastradas" e na "Tela de detalhes do item". */
@Schema(description = "Peça ou insumo em estoque.")
public record InventoryItemResponseModel(
		@Schema(description = "Identificador do item.") UUID id,
		@Schema(example = "Filtro de óleo") String name,
		@Schema(example = "Compatível com motores 1.0 e 1.3") String description,
		@Schema(example = "PART") InventoryItemType type,
		@Schema(example = "UNIT") UnitOfMeasure unitOfMeasure,
		@Schema(description = "Preço por unidade de medida.") MoneyResponseModel unitPrice,
		@Schema(description = "Quantidade que existe fisicamente.", example = "12.000") BigDecimal onHandQuantity,
		@Schema(description = "Quantidade comprometida com OS em andamento.", example = "2.000")
		BigDecimal reservedQuantity,
		@Schema(description = "Em mãos menos reservada: o que ainda pode ser reservado.", example = "10.000")
		BigDecimal availableQuantity) {
}
