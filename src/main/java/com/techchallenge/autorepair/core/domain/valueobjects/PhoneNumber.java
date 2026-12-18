package com.techchallenge.autorepair.core.domain.valueobjects;

import com.techchallenge.autorepair.core.domain.exceptions.DomainException;

/**
 * Telefone de contato do cliente, guardado só com os dígitos.
 * <p>
 * Aceita um número brasileiro com DDD, fixo ({@code 1133334444}) ou celular
 * ({@code 11987654321}), com ou sem o código do país 55 na frente. Parênteses, espaços,
 * hífens, pontos e o {@code +} são descartados.
 */
public record PhoneNumber(String value) {

	/** DDI 55 opcional, DDD sem zero, e fixo (8 dígitos, começando de 2 a 8) ou celular (9 + 8 dígitos). */
	private static final String FORMAT = "(55)?[1-9]{2}(9\\d{8}|[2-8]\\d{7})";

	public PhoneNumber {
		if (value == null || value.isBlank()) {
			throw new DomainException("O telefone é obrigatório.");
		}
		value = value.replaceAll("[\\s().+\\-]", "");
		if (!value.matches(FORMAT)) {
			throw new DomainException("Telefone inválido: informe o DDD e o número, como (11) 98765-4321.");
		}
	}

	public static PhoneNumber of(String value) {
		return new PhoneNumber(value);
	}

}
