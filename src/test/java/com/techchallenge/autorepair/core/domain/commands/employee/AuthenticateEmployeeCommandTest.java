package com.techchallenge.autorepair.core.domain.commands.employee;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.techchallenge.autorepair.core.domain.exceptions.DomainException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

class AuthenticateEmployeeCommandTest {

	@Test
	void shouldKeepUsernameAndPassword() {
		AuthenticateEmployeeCommand command = new AuthenticateEmployeeCommand("maria", "s3nha");

		assertThat(command.username()).isEqualTo("maria");
		assertThat(command.password()).isEqualTo("s3nha");
	}

	@ParameterizedTest
	@NullAndEmptySource
	@ValueSource(strings = { " ", "\t" })
	void shouldNotBeCreatedWithoutUsername(String username) {
		assertThatThrownBy(() -> new AuthenticateEmployeeCommand(username, "s3nha"))
			.isInstanceOf(DomainException.class)
			.hasMessage("O login do funcionário é obrigatório.");
	}

	@ParameterizedTest
	@NullAndEmptySource
	@ValueSource(strings = { " " })
	void shouldNotBeCreatedWithoutPassword(String password) {
		assertThatThrownBy(() -> new AuthenticateEmployeeCommand("maria", password))
			.isInstanceOf(DomainException.class)
			.hasMessage("A senha do funcionário é obrigatória.");
	}

	@Test
	void shouldNotExposePasswordInToString() {
		assertThat(new AuthenticateEmployeeCommand("maria", "s3nha").toString())
			.contains("maria")
			.doesNotContain("s3nha");
	}

}
