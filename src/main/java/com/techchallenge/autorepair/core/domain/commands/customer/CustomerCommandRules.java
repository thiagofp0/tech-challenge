package com.techchallenge.autorepair.core.domain.commands.customer;

import java.util.UUID;

import com.techchallenge.autorepair.core.domain.entities.Customer;
import com.techchallenge.autorepair.core.domain.exceptions.DomainException;
import com.techchallenge.autorepair.core.domain.valueobjects.CustomerDocument;
import com.techchallenge.autorepair.core.domain.valueobjects.Email;
import com.techchallenge.autorepair.core.domain.valueobjects.PhoneNumber;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;

/**
 * Regras de entrada repetidas nos comandos do cliente, para a mesma regra ter a mesma
 * mensagem em todos eles. Só olha o valor recebido, nunca dados gravados (ADR-0019).
 * Visível apenas dentro do pacote dos comandos.
 */
@NoArgsConstructor(access = AccessLevel.PRIVATE)
final class CustomerCommandRules {

	static void requireId(UUID customerId) {
		if (customerId == null) {
			throw new DomainException("O identificador do cliente é obrigatório.");
		}
	}

	static String requireName(String name) {
		String trimmed = name == null ? "" : name.strip();
		if (trimmed.isEmpty()) {
			throw new DomainException("O nome do cliente é obrigatório.");
		}
		if (trimmed.length() > Customer.NAME_MAX_LENGTH) {
			throw new DomainException(
					"O nome do cliente deve ter no máximo " + Customer.NAME_MAX_LENGTH + " caracteres.");
		}
		return trimmed;
	}

	static void requireContactDetails(CustomerDocument document, Email email, PhoneNumber phone) {
		if (document == null) {
			throw new DomainException("O documento do cliente é obrigatório.");
		}
		if (email == null) {
			throw new DomainException("O e-mail é obrigatório.");
		}
		if (phone == null) {
			throw new DomainException("O telefone é obrigatório.");
		}
	}

}
