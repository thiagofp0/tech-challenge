package com.techchallenge.autorepair.core.domain.entities;

import java.util.UUID;

import com.techchallenge.autorepair.core.domain.enums.EmployeeRole;
import com.techchallenge.autorepair.core.domain.exceptions.DomainException;
import lombok.EqualsAndHashCode;
import lombok.Getter;

/**
 * Funcionário da oficina com acesso ao sistema: atendente, mecânico ou administrador,
 * conforme o {@link EmployeeRole}. Faz login com usuário e senha para obter o JWT das
 * APIs administrativas (ADR-0008). O cliente não é funcionário e não faz login.
 * <p>
 * O construtor garante que o funcionário é válido. A senha em texto nunca é guardada:
 * o modelo só conhece o hash, que não entra no {@code toString}. As regras do login
 * ficam na {@code AuthApplication}. Como entidade, dois funcionários são iguais
 * quando têm o mesmo id.
 */
@Getter
@EqualsAndHashCode(onlyExplicitlyIncluded = true)
public class Employee {

	private static final int USERNAME_MAX_LENGTH = 50;
	private static final int NAME_MAX_LENGTH = 150;

	@EqualsAndHashCode.Include
	private final UUID id;
	private final String username;
	private final String passwordHash;
	private final String name;
	private final EmployeeRole role;
	private final boolean active;

	public Employee(UUID id, String username, String passwordHash, String name, EmployeeRole role,
			boolean active) {
		if (id == null) {
			throw new DomainException("O identificador do funcionário é obrigatório.");
		}
		this.id = id;
		this.username = requireText(username, "O login do funcionário é obrigatório.", USERNAME_MAX_LENGTH,
				"O login do funcionário deve ter no máximo " + USERNAME_MAX_LENGTH + " caracteres.");
		if (passwordHash == null || passwordHash.isBlank()) {
			throw new DomainException("O hash da senha do funcionário é obrigatório.");
		}
		this.passwordHash = passwordHash;
		this.name = requireText(name, "O nome do funcionário é obrigatório.", NAME_MAX_LENGTH,
				"O nome do funcionário deve ter no máximo " + NAME_MAX_LENGTH + " caracteres.");
		if (role == null) {
			throw new DomainException("O papel do funcionário é obrigatório.");
		}
		this.role = role;
		this.active = active;
	}

	private static String requireText(String value, String requiredMessage, int maxLength, String lengthMessage) {
		if (value == null || value.isBlank()) {
			throw new DomainException(requiredMessage);
		}
		if (value.length() > maxLength) {
			throw new DomainException(lengthMessage);
		}
		return value;
	}

}
