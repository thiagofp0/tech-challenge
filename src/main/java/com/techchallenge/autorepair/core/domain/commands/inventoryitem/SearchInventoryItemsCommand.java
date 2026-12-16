package com.techchallenge.autorepair.core.domain.commands.inventoryitem;

import com.techchallenge.autorepair.core.domain.base.query.pagination.Pagination;
import com.techchallenge.autorepair.core.domain.entities.InventoryItem;
import com.techchallenge.autorepair.core.domain.enums.InventoryItemType;
import com.techchallenge.autorepair.core.domain.exceptions.DomainException;

/**
 * Comando "Identifica a peça/insumo no sistema" sobre o modelo de leitura "Listagem de
 * peças cadastradas" (fluxo 3.2 do Event Storming, ADR-0017).
 * <p>
 * Os filtros são opcionais: o tipo e um trecho do nome (sem diferenciar maiúsculas). Um
 * trecho em branco vira ausente. A página é obrigatória (ADR-0018).
 */
public record SearchInventoryItemsCommand(InventoryItemType type, String nameContains, Pagination pagination) {

	public SearchInventoryItemsCommand {
		nameContains = nameContains == null || nameContains.isBlank() ? null : nameContains.strip();
		if (nameContains != null && nameContains.length() > InventoryItem.NAME_MAX_LENGTH) {
			throw new DomainException(
					"O trecho do nome pesquisado deve ter no máximo " + InventoryItem.NAME_MAX_LENGTH + " caracteres.");
		}
		if (pagination == null) {
			throw new DomainException("A paginação é obrigatória.");
		}
	}

}
