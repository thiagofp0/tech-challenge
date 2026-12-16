package com.techchallenge.autorepair.core.domain.commands.inventoryitem;

import com.techchallenge.autorepair.core.domain.entities.InventoryItem;
import com.techchallenge.autorepair.core.domain.enums.InventoryItemType;
import com.techchallenge.autorepair.core.domain.enums.UnitOfMeasure;
import com.techchallenge.autorepair.core.domain.exceptions.DomainException;
import com.techchallenge.autorepair.core.domain.valueobjects.Money;

/**
 * Comando "Cadastrar nova peça/insumo" (fluxo 3.1 do Event Storming, ADR-0017).
 * <p>
 * Valida só o que está no pedido (ADR-0019): nome obrigatório com até
 * {@value InventoryItem#NAME_MAX_LENGTH} caracteres, tipo, unidade de medida e preço
 * informados. A unicidade do nome depende dos itens já cadastrados e fica na
 * {@code InventoryItemApplication}. Nome e descrição chegam sem espaços nas pontas, e
 * uma descrição em branco vira ausente.
 */
public record RegisterInventoryItemCommand(String name, String description, InventoryItemType type,
		UnitOfMeasure unitOfMeasure, Money unitPrice) {

	public RegisterInventoryItemCommand {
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
