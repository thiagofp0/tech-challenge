package com.techchallenge.autorepair.core.domain.commands.employee;

import com.techchallenge.autorepair.core.domain.exceptions.DomainException;

/**
 * Comando "autenticar funcionário": o login e a senha digitados (ADR-0017).
 * <p>
 * Como toda entrada que chega ao core, valida a própria construção: login e senha
 * são obrigatórios. Com isso a {@code AuthApplication} recebe um comando já válido e
 * cuida só das regras de negócio. O limite de tamanho do login não é conferido aqui:
 * um login longo demais simplesmente não existe, e recebe a mesma resposta de
 * credenciais inválidas.
 */
public record AuthenticateEmployeeCommand(String username, String password) {

	public AuthenticateEmployeeCommand {
		if (username == null || username.isBlank()) {
			throw new DomainException("O login do funcionário é obrigatório.");
		}
		if (password == null || password.isBlank()) {
			throw new DomainException("A senha do funcionário é obrigatória.");
		}
	}

	/** A senha não aparece em logs nem em mensagens de erro. */
	@Override
	public String toString() {
		return "AuthenticateEmployeeCommand[username=" + username + ", password=***]";
	}

}
