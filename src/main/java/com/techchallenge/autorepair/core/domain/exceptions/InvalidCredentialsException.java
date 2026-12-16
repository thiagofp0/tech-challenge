package com.techchallenge.autorepair.core.domain.exceptions;

/**
 * Falha na autenticação do funcionário: usuário inexistente, senha errada ou
 * funcionário inativo. Na API vira 401 Unauthorized (ADR-0011).
 * <p>
 * A mensagem é a mesma em todos os casos, para não revelar quais logins existem.
 * Não estende {@link DomainException}, que vira 422.
 */
public class InvalidCredentialsException extends RuntimeException {

	public static final String MESSAGE = "Usuário ou senha inválidos.";

	public InvalidCredentialsException() {
		super(MESSAGE);
	}

}
