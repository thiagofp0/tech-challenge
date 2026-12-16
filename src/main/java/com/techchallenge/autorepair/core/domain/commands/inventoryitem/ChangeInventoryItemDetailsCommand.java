package com.techchallenge.autorepair.core.domain.commands.inventoryitem;

import java.util.UUID;

import com.techchallenge.autorepair.core.domain.entities.InventoryItem;
import com.techchallenge.autorepair.core.domain.enums.InventoryItemType;
import com.techchallenge.autorepair.core.domain.enums.UnitOfMeasure;
import com.techchallenge.autorepair.core.domain.exceptions.DomainException;
import com.techchallenge.autorepair.core.domain.valueobjects.Money;

/**
 * Comando "Altera os detalhes da peça/insumo" (fluxo 3.2 do Event Storming, ADR-0017):
 * o item e os novos nome, descrição, tipo, unidade de medida e preço. As quantidades
 * não mudam por edição.
 * <p>
 * Valida só o que está no pedido (ADR-0019), com as mesmas regras do cadastro. As
 * regras que dependem do item gravado (ele existe, a unidade só muda sem saldo, o
 * nome continua único) ficam na {@code InventoryItemApplication}.
 *
 * @see InventoryItem
 */
public record ChangeInventoryItemDetailsCommand(UUID inventoryItemId, String name, String description,
		InventoryItemType type, UnitOfMeasure unitOfMeasure, Money unitPrice) {

	public ChangeInventoryItemDetailsCommand {
		InventoryItemCommandRules.requireId(inventoryItemId);
		name = InventoryItemCommandRules.requireName(name);
		description = InventoryItemCommandRules.normalizeDescription(description);
		if (type == null) {
			throw new DomainException("O tipo da peça/insumo é obrigatório.");
		}
		if (unitOfMeasure == null) {
			throw new DomainException("A unidade de medida da peça/insumo é obrigatória.");
		}
		if (unitPrice == null) {
			throw new DomainException("O preço unitário da peça/insumo é obrigatório.");
		}
	}

}
