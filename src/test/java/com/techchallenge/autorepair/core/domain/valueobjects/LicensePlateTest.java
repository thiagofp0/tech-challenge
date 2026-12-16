package com.techchallenge.autorepair.core.domain.valueobjects;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.techchallenge.autorepair.core.domain.exceptions.DomainException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

class LicensePlateTest {

	@Test
	void shouldAcceptOldPattern() {
		assertThat(LicensePlate.of("ABC1234").value()).isEqualTo("ABC1234");
	}

	@Test
	void shouldAcceptMercosulPattern() {
		assertThat(LicensePlate.of("ABC1D23").value()).isEqualTo("ABC1D23");
	}

	@Test
	void shouldNormalizeToUppercaseWithoutHyphenOrSpaces() {
		assertThat(LicensePlate.of(" abc-1234 ").value()).isEqualTo("ABC1234");
	}

	@ParameterizedTest
	@ValueSource(strings = { "abc1d23", "ABC 1D23", "abc-1d23", " Abc1D23\t" })
	void shouldNormalizeMercosulPlate(String value) {
		assertThat(LicensePlate.of(value).value()).isEqualTo("ABC1D23");
	}

	@ParameterizedTest
	@ValueSource(strings = { "ZZZ9Z99", "AAA0A00", "XYZ0000", "QWE9999" })
	void shouldAcceptBoundaryLettersAndDigits(String value) {
		assertThat(LicensePlate.of(value).value()).isEqualTo(value);
	}

	@ParameterizedTest
	@ValueSource(strings = { "A1C1234", "AB31234", "ABCA234", "ABC12A4", "ABC123A", "ABC_1234", "ABC1Ç23" })
	void shouldRejectWrongCharacterInEachPosition(String value) {
		assertThatThrownBy(() -> LicensePlate.of(value))
				.isInstanceOf(DomainException.class)
				.hasMessage("Placa inválida: use o padrão ABC1234 ou o Mercosul ABC1D23.");
	}

	@ParameterizedTest
	@ValueSource(strings = { "AB1234", "ABCD123", "ABC123", "ABC12345", "1BC1234", "ABCD234", "ABC1DD3", "ABC1D2E",
			"ABÇ1234", "ABC.1234" })
	void shouldRejectInvalidPlate(String value) {
		assertThatThrownBy(() -> LicensePlate.of(value))
				.isInstanceOf(DomainException.class)
				.hasMessage("Placa inválida: use o padrão ABC1234 ou o Mercosul ABC1D23.");
	}

	@ParameterizedTest
	@NullAndEmptySource
	@ValueSource(strings = "  ")
	void shouldRequirePlate(String value) {
		assertThatThrownBy(() -> LicensePlate.of(value))
				.isInstanceOf(DomainException.class)
				.hasMessage("A placa do veículo é obrigatória.");
	}

	@Test
	void shouldBeEqualWhenSameNormalizedValue() {
		assertThat(LicensePlate.of("abc-1d23")).isEqualTo(LicensePlate.of("ABC1D23"))
				.hasSameHashCodeAs(LicensePlate.of("ABC1D23"));
	}

	@Test
	void shouldNotBeEqualToOldPatternWithSameCharacters() {
		assertThat(LicensePlate.of("ABC1D23")).isNotEqualTo(LicensePlate.of("ABC1423"));
	}

}
