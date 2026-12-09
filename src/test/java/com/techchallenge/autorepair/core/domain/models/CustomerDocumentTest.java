package com.techchallenge.autorepair.core.domain.models;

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
				.isEqualTo(CustomerDocument.of(DocumentType.CPF, "52998224725"));
	}

}
