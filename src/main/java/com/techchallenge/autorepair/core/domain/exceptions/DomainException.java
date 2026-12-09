package com.techchallenge.autorepair.core.domain.exceptions;

/**
 * Violação de uma regra de negócio (ex.: transição de status inválida, estoque
 * insuficiente). Na API vira 422 Unprocessable Content (ADR-0011).
 * <p>
 * A mensagem é exibida ao usuário, por isso é escrita em português.
 */
public class DomainException extends RuntimeException {

	public DomainException(String message) {
		super(message);
	}

}
