package com.techchallenge.autorepair.core.domain.valueobjects;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.techchallenge.autorepair.core.domain.enums.DocumentType;
import com.techchallenge.autorepair.core.domain.exceptions.DomainException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

class CustomerDocumentTest {

	@Test
	void shouldCreateValidCpf() {
		CustomerDocument document = CustomerDocument.of(DocumentType.CPF, "52998224725");

		assertThat(document.type()).isEqualTo(DocumentType.CPF);
		assertThat(document.number()).isEqualTo("52998224725");
	}

	@Test
	void shouldStripPunctuationFromFormattedCpf() {
		CustomerDocument document = CustomerDocument.of(DocumentType.CPF, " 529.982.247-25 ");

		assertThat(document.number()).isEqualTo("52998224725");
	}

	@ParameterizedTest
	@ValueSource(strings = { "52998224724", "52998224715", "5299822472", "529982247250", "11111111111", "5299822472A" })
	void shouldRejectInvalidCpf(String number) {
		assertThatThrownBy(() -> CustomerDocument.of(DocumentType.CPF, number))
				.isInstanceOf(DomainException.class)
				.hasMessage("CPF inválido.");
	}

	@Test
	void shouldCreateValidNumericCnpj() {
		CustomerDocument document = CustomerDocument.of(DocumentType.CNPJ, "11.222.333/0001-81");

		assertThat(document.type()).isEqualTo(DocumentType.CNPJ);
		assertThat(document.number()).isEqualTo("11222333000181");
	}

	@Test
	void shouldCreateValidAlphanumericCnpj() {
		CustomerDocument document = CustomerDocument.of(DocumentType.CNPJ, "12.abc.345/01de-35");

		assertThat(document.number()).isEqualTo("12ABC34501DE35");
	}

	@ParameterizedTest
	@ValueSource(strings = { "11222333000182", "11222333000191", "1122233300018", "112223330001811",
			"00000000000000", "12ABC34501DE3A", "12ABC34501DE36", "12ABC345#1DE35" })
	void shouldRejectInvalidCnpj(String number) {
		assertThatThrownBy(() -> CustomerDocument.of(DocumentType.CNPJ, number))
				.isInstanceOf(DomainException.class)
				.hasMessage("CNPJ inválido.");
	}

	@Test
	void shouldAcceptCpfWhoseCheckDigitsAreZero() {
		assertThat(CustomerDocument.of(DocumentType.CPF, "100.000.037-00").number()).isEqualTo("10000003700");
	}

	@Test
	void shouldAcceptCnpjWhoseCheckDigitsAreZero() {
		assertThat(CustomerDocument.of(DocumentType.CNPJ, "10.000.001/9000-00").number()).isEqualTo("10000001900000");
	}

	@ParameterizedTest
	@ValueSource(strings = { "00000000000", "22222222222", "33333333333", "44444444444", "55555555555",
			"66666666666", "77777777777", "88888888888", "99999999999" })
	void shouldRejectCpfWithAllDigitsEqualEvenThoughCheckDigitsMatch(String number) {
		assertThatThrownBy(() -> CustomerDocument.of(DocumentType.CPF, number))
				.isInstanceOf(DomainException.class)
				.hasMessage("CPF inválido.");
	}

	@ParameterizedTest
	@ValueSource(strings = { "11111111111111", "AAAAAAAAAAAAAA" })
	void shouldRejectCnpjWithAllCharactersEqual(String number) {
		assertThatThrownBy(() -> CustomerDocument.of(DocumentType.CNPJ, number))
				.isInstanceOf(DomainException.class)
				.hasMessage("CNPJ inválido.");
	}

	@ParameterizedTest
	@ValueSource(strings = { "25998224725", "52998224752", "59298224725" })
	void shouldRejectCpfWithSwappedDigits(String number) {
		assertThatThrownBy(() -> CustomerDocument.of(DocumentType.CPF, number))
				.isInstanceOf(DomainException.class)
				.hasMessage("CPF inválido.");
	}

	@ParameterizedTest
	@ValueSource(strings = { "529 982 247 25", "529.982.247/25", "529-982-247.25", "\t52998224725\n" })
	void shouldIgnoreSpacesAndMixedSeparators(String number) {
		assertThat(CustomerDocument.of(DocumentType.CPF, number).number()).isEqualTo("52998224725");
	}

	@ParameterizedTest
	@ValueSource(strings = { "529_982_247_25", "529,982,247,25", "529982247+25" })
	void shouldRejectUnsupportedSeparators(String number) {
		assertThatThrownBy(() -> CustomerDocument.of(DocumentType.CPF, number))
				.isInstanceOf(DomainException.class)
				.hasMessage("CPF inválido.");
	}

	@ParameterizedTest
	@ValueSource(strings = { "ABCDEFGHIJ0107", "abcdefghij0107", "Z9Y8X7W6V5U429", "z9.y8x.7w6/v5u4-29" })
	void shouldAcceptAlphanumericCnpjWithManyLetters(String number) {
		assertThat(CustomerDocument.of(DocumentType.CNPJ, number).number()).isIn("ABCDEFGHIJ0107", "Z9Y8X7W6V5U429");
	}

	@ParameterizedTest
	@ValueSource(strings = { "ABCDEFGHIJ0108", "ABCDEFGHIK0107", "BACDEFGHIJ0107" })
	void shouldRejectAlphanumericCnpjWithWrongCheckDigitOrChangedLetter(String number) {
		assertThatThrownBy(() -> CustomerDocument.of(DocumentType.CNPJ, number))
				.isInstanceOf(DomainException.class)
				.hasMessage("CNPJ inválido.");
	}

	@Test
	void shouldNotAcceptLettersInCpf() {
		assertThatThrownBy(() -> CustomerDocument.of(DocumentType.CPF, "ABC98224725"))
				.isInstanceOf(DomainException.class)
				.hasMessage("CPF inválido.");
	}

	@Test
	void shouldNotAcceptCpfNumberAsCnpj() {
		assertThatThrownBy(() -> CustomerDocument.of(DocumentType.CNPJ, "52998224725"))
				.isInstanceOf(DomainException.class);
	}

	@Test
	void shouldRequireDocumentType() {
		assertThatThrownBy(() -> CustomerDocument.of(null, "52998224725"))
				.isInstanceOf(DomainException.class)
				.hasMessage("O tipo do documento é obrigatório.");
	}

	@ParameterizedTest
	@NullAndEmptySource
	@ValueSource(strings = "   ")
	void shouldRequireDocumentNumber(String number) {
		assertThatThrownBy(() -> CustomerDocument.of(DocumentType.CPF, number))
				.isInstanceOf(DomainException.class)
				.hasMessage("O número do documento é obrigatório.");
	}

	@Test
	void shouldBeEqualWhenSameTypeAndNumber() {
		assertThat(CustomerDocument.of(DocumentType.CPF, "529.982.247-25"))
				.isEqualTo(CustomerDocument.of(DocumentType.CPF, "52998224725"))
				.hasSameHashCodeAs(CustomerDocument.of(DocumentType.CPF, "52998224725"));
	}

	@Test
	void shouldNotBeEqualWhenNumbersDiffer() {
		assertThat(CustomerDocument.of(DocumentType.CPF, "52998224725"))
				.isNotEqualTo(CustomerDocument.of(DocumentType.CPF, "10000003700"));
	}

	@Test
	void shouldNotAcceptCnpjNumberAsCpf() {
		assertThatThrownBy(() -> CustomerDocument.of(DocumentType.CPF, "11222333000181"))
				.isInstanceOf(DomainException.class)
				.hasMessage("CPF inválido.");
	}

}
