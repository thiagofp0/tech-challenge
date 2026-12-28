package com.techchallenge.autorepair.core.domain.commands.repairjob;

import java.util.UUID;

import com.techchallenge.autorepair.core.domain.entities.RepairJob;
import com.techchallenge.autorepair.core.domain.exceptions.DomainException;
import com.techchallenge.autorepair.core.domain.valueobjects.Money;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;

/**
 * Regras de entrada repetidas nos comandos do serviço do catálogo, para a mesma regra
 * ter a mesma mensagem em todos eles. Só olha o valor recebido, nunca dados gravados
 * (ADR-0019). Visível apenas dentro do pacote dos comandos.
 */
@NoArgsConstructor(access = AccessLevel.PRIVATE)
final class RepairJobCommandRules {

	static void requireId(UUID repairJobId) {
		if (repairJobId == null) {
			throw new DomainException("O identificador do serviço é obrigatório.");
		}
	}

	static String requireName(String name) {
		String trimmed = name == null ? "" : name.strip();
		if (trimmed.isEmpty()) {
			throw new DomainException("O nome do serviço é obrigatório.");
		}
		if (trimmed.length() > RepairJob.NAME_MAX_LENGTH) {
			throw new DomainException(
					"O nome do serviço deve ter no máximo " + RepairJob.NAME_MAX_LENGTH + " caracteres.");
		}
		return trimmed;
	}

	static String normalizeDescription(String description) {
		return description == null || description.isBlank() ? null : description.strip();
	}

	static void requirePrice(Money price) {
		if (price == null) {
			throw new DomainException("O preço do serviço é obrigatório.");
		}
	}

}
