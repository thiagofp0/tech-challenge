package com.techchallenge.autorepair.core.domain.entities;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.UUID;

import com.techchallenge.autorepair.core.domain.enums.EmployeeRole;
import com.techchallenge.autorepair.core.domain.exceptions.DomainException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

class EmployeeTest {

	private static final UUID ID = UUID.randomUUID();
	private static final String PASSWORD_HASH = "hash-da-senha";

	@ParameterizedTest
	@EnumSource(EmployeeRole.class)
	void shouldCreateEmployeeWithEachRole(EmployeeRole role) {
		Employee employee = new Employee(ID, "maria", PASSWORD_HASH, "Maria Souza", role, true);

		assertThat(employee.getId()).isEqualTo(ID);
		assertThat(employee.getUsername()).isEqualTo("maria");
		assertThat(employee.getPasswordHash()).isEqualTo(PASSWORD_HASH);
		assertThat(employee.getName()).isEqualTo("Maria Souza");
		assertThat(employee.getRole()).isEqualTo(role);
		assertThat(employee.isActive()).isTrue();
	}

	@Test
	void shouldCreateInactiveEmployee() {
		assertThat(new Employee(ID, "maria", PASSWORD_HASH, "Maria", EmployeeRole.MECHANIC, false).isActive())
			.isFalse();
	}

	@Test
	void shouldNotCreateEmployeeWithoutId() {
		assertThatThrownBy(() -> new Employee(null, "maria", PASSWORD_HASH, "Maria", EmployeeRole.MECHANIC, true))
			.isInstanceOf(DomainException.class)
			.hasMessage("O identificador do funcionário é obrigatório.");
	}

	@ParameterizedTest
	@NullAndEmptySource
	@ValueSource(strings = { " ", "\t" })
	void shouldNotCreateEmployeeWithoutUsername(String username) {
		assertThatThrownBy(() -> new Employee(ID, username, PASSWORD_HASH, "Maria", EmployeeRole.MECHANIC, true))
			.isInstanceOf(DomainException.class)
			.hasMessage("O login do funcionário é obrigatório.");
	}

	@Test
	void shouldAcceptUsernameWithFiftyCharacters() {
		String username = "a".repeat(50);

		assertThat(new Employee(ID, username, PASSWORD_HASH, "Maria", EmployeeRole.MECHANIC, true).getUsername())
			.isEqualTo(username);
	}

	@Test
	void shouldNotCreateEmployeeWithUsernameLongerThanFiftyCharacters() {
		String username = "a".repeat(51);

		assertThatThrownBy(() -> new Employee(ID, username, PASSWORD_HASH, "Maria", EmployeeRole.MECHANIC, true))
			.isInstanceOf(DomainException.class)
			.hasMessage("O login do funcionário deve ter no máximo 50 caracteres.");
	}

	@ParameterizedTest
	@NullAndEmptySource
	@ValueSource(strings = { " " })
	void shouldNotCreateEmployeeWithoutPasswordHash(String passwordHash) {
		assertThatThrownBy(() -> new Employee(ID, "maria", passwordHash, "Maria", EmployeeRole.MECHANIC, true))
			.isInstanceOf(DomainException.class)
			.hasMessage("O hash da senha do funcionário é obrigatório.");
	}

	@ParameterizedTest
	@NullAndEmptySource
	@ValueSource(strings = { " " })
	void shouldNotCreateEmployeeWithoutName(String name) {
		assertThatThrownBy(() -> new Employee(ID, "maria", PASSWORD_HASH, name, EmployeeRole.MECHANIC, true))
			.isInstanceOf(DomainException.class)
			.hasMessage("O nome do funcionário é obrigatório.");
	}

	@Test
	void shouldNotCreateEmployeeWithNameLongerThan150Characters() {
		String name = "a".repeat(151);

		assertThatThrownBy(() -> new Employee(ID, "maria", PASSWORD_HASH, name, EmployeeRole.MECHANIC, true))
			.isInstanceOf(DomainException.class)
			.hasMessage("O nome do funcionário deve ter no máximo 150 caracteres.");
	}

	@Test
	void shouldNotCreateEmployeeWithoutRole() {
		assertThatThrownBy(() -> new Employee(ID, "maria", PASSWORD_HASH, "Maria", null, true))
			.isInstanceOf(DomainException.class)
			.hasMessage("O papel do funcionário é obrigatório.");
	}

	@Test
	void shouldBeEqualToAnotherEmployeeWithSameId() {
		Employee employee = new Employee(ID, "maria", PASSWORD_HASH, "Maria", EmployeeRole.MECHANIC, true);
		Employee sameId = new Employee(ID, "outro", "outro-hash", "Outro Nome", EmployeeRole.ADMINISTRATOR, false);
		Employee otherId = new Employee(UUID.randomUUID(), "maria", PASSWORD_HASH, "Maria", EmployeeRole.MECHANIC,
				true);

		assertThat(employee).isEqualTo(sameId).hasSameHashCodeAs(sameId).isNotEqualTo(otherId);
	}

	@Test
	void shouldNotExposePasswordHashInToString() {
		Employee employee = new Employee(ID, "maria", PASSWORD_HASH, "Maria", EmployeeRole.MECHANIC, true);

		assertThat(employee.toString()).doesNotContain(PASSWORD_HASH);
	}

}
