package com.techchallenge.autorepair.core.domain.valueobjects;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.techchallenge.autorepair.core.domain.exceptions.DomainException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

class PhoneNumberTest {

	private static final String INVALID_MESSAGE = "Telefone inválido: informe o DDD e o número, como (11) 98765-4321.";

	@ParameterizedTest
	@CsvSource(delimiter = '|', value = { "(11) 98765-4321|11987654321", "11 3333-4444|1133334444",
			"+55 (11) 98765-4321|5511987654321", "55 21 2222.3333|552122223333", "1133334444|1133334444" })
	void shouldKeepOnlyTheDigits(String value, String expected) {
		assertThat(PhoneNumber.of(value).value()).isEqualTo(expected);
	}

	@ParameterizedTest
	@ValueSource(strings = { "987654321", "01987654321", "10987654321", "1198765432", "119876543210", "1113334444",
			"1193334444", "(11) 8765-432", "11 98765-432a", "55119876543210", "+1 415 555 2671" })
	void shouldRejectInvalidNumbers(String value) {
		assertThatThrownBy(() -> PhoneNumber.of(value))
			.isInstanceOf(DomainException.class)
			.hasMessage(INVALID_MESSAGE);
	}

	@ParameterizedTest
	@NullAndEmptySource
	@ValueSource(strings = "  ")
	void shouldRequireTheNumber(String value) {
		assertThatThrownBy(() -> PhoneNumber.of(value))
			.isInstanceOf(DomainException.class)
			.hasMessage("O telefone é obrigatório.");
	}

	@Test
	void shouldBeEqualWhenSameDigits() {
		assertThat(PhoneNumber.of("(11) 98765-4321")).isEqualTo(PhoneNumber.of("11987654321"))
			.hasSameHashCodeAs(PhoneNumber.of("11 98765 4321"));
	}

}
