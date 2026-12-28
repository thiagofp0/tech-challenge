package com.techchallenge.autorepair.core.domain.base.events;

import java.util.Objects;

import lombok.AccessLevel;
import lombok.NoArgsConstructor;

/** Regras de construção comuns aos eventos de domínio: os dados do fato são obrigatórios. */
@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class DomainEventRules {

	/**
	 * Confere um dado obrigatório do evento. Um evento é criado pela Application a partir de
	 * um estado já validado, então um dado faltando é erro de programação, não do usuário.
	 */
	public static <T> T require(T value, String field) {
		return Objects.requireNonNull(value, () -> "O evento de domínio exige " + field + ".");
	}

}
