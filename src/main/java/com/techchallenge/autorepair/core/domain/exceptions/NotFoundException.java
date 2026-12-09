package com.techchallenge.autorepair.core.domain.exceptions;

/**
 * O recurso pedido não existe (ou, na consulta do cliente, não pode ser revelado:
 * ADR-0007). Na API vira 404 Not Found (ADR-0011).
 * <p>
 * A mensagem é exibida ao usuário, por isso é escrita em português.
 */
public class NotFoundException extends RuntimeException {

	public NotFoundException(String message) {
		super(message);
	}

}
