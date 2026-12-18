package com.techchallenge.autorepair.core.domain.valueobjects;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.techchallenge.autorepair.core.domain.exceptions.DomainException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

class EmailTest {

	@ParameterizedTest
	@ValueSource(strings = { "maria@exemplo.com", "maria.silva+oficina@exemplo.com.br", "a_b-c@sub-dominio.exemplo.io",
			"o'neil@exemplo.com", "123@exemplo.co" })
	void shouldAcceptValidAddresses(String value) {
		assertThat(Email.of(value).value()).isEqualTo(value);
	}

	@Test
	void shouldTrimAndLowercaseOnlyTheDomain() {
		assertThat(Email.of("  Maria.Silva@Exemplo.COM ").value()).isEqualTo("Maria.Silva@exemplo.com");
	}

	@ParameterizedTest
	@ValueSource(strings = { "maria", "maria@", "@exemplo.com", "maria@exemplo", "maria@@exemplo.com",
			"maria silva@exemplo.com", "maria..silva@exemplo.com", ".maria@exemplo.com", "maria.@exemplo.com",
			"maria@-exemplo.com", "maria@exemplo-.com", "maria@exemplo..com", "maria@exemplo.c", "maria@exemplo.c0m" })
	void shouldRejectInvalidAddresses(String value) {
		assertThatThrownBy(() -> Email.of(value)).isInstanceOf(DomainException.class).hasMessage("E-mail inválido.");
	}

	@ParameterizedTest
	@NullAndEmptySource
	@ValueSource(strings = "  ")
	void shouldRequireTheAddress(String value) {
		assertThatThrownBy(() -> Email.of(value))
			.isInstanceOf(DomainException.class)
			.hasMessage("O e-mail é obrigatório.");
	}

	@Test
	void shouldLimitTheLength() {
		String domain = "@exemplo.com";
		String atTheLimit = "a".repeat(Email.MAX_LENGTH - domain.length()) + domain;

		assertThat(Email.of(" " + atTheLimit + " ").value()).hasSize(Email.MAX_LENGTH);
		assertThatThrownBy(() -> Email.of("a" + atTheLimit))
			.isInstanceOf(DomainException.class)
			.hasMessage("O e-mail deve ter no máximo 254 caracteres.");
	}

	@Test
	void shouldBeEqualWhenSameNormalizedValue() {
		assertThat(Email.of("maria@EXEMPLO.com")).isEqualTo(Email.of(" maria@exemplo.com"))
			.hasSameHashCodeAs(Email.of("maria@exemplo.com"));
		assertThat(Email.of("Maria@exemplo.com")).isNotEqualTo(Email.of("maria@exemplo.com"));
	}

}
