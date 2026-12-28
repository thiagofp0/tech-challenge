package com.techchallenge.autorepair.core.domain.commands.inventoryitem;

import java.util.UUID;

import com.techchallenge.autorepair.core.domain.entities.InventoryItem;
import com.techchallenge.autorepair.core.domain.exceptions.DomainException;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;

/**
 * Regras de entrada repetidas nos comandos de peça/insumo, para a mesma regra ter a
 * mesma mensagem em todos eles. Só olha o valor recebido, nunca dados gravados
 * (ADR-0019). Visível apenas dentro do pacote dos comandos.
 */
@NoArgsConstructor(access = AccessLevel.PRIVATE)
final class InventoryItemCommandRules {

	static void requireId(UUID inventoryItemId) {
		if (inventoryItemId == null) {
			throw new DomainException("O identificador da peça/insumo é obrigatório.");
		}
	}

	static String requireName(String name) {
		String trimmed = name == null ? "" : name.strip();
		if (trimmed.isEmpty()) {
			throw new DomainException("O nome da peça/insumo é obrigatório.");
		}
		if (trimmed.length() > InventoryItem.NAME_MAX_LENGTH) {
			throw new DomainException(
					"O nome da peça/insumo deve ter no máximo " + InventoryItem.NAME_MAX_LENGTH + " caracteres.");
		}
		return trimmed;
	}

	static String normalizeDescription(String description) {
		return description == null || description.isBlank() ? null : description.strip();
	}

}
