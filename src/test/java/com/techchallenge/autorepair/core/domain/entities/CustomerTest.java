package com.techchallenge.autorepair.core.domain.entities;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.UUID;

import com.techchallenge.autorepair.core.domain.enums.DocumentType;
import com.techchallenge.autorepair.core.domain.exceptions.DomainException;
import com.techchallenge.autorepair.core.domain.valueobjects.CustomerDocument;
import com.techchallenge.autorepair.core.domain.valueobjects.Email;
import com.techchallenge.autorepair.core.domain.valueobjects.PhoneNumber;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

class CustomerTest {

	private static final UUID ID = UUID.randomUUID();
	private static final CustomerDocument CPF = CustomerDocument.of(DocumentType.CPF, "529.982.247-25");
	private static final Email EMAIL = Email.of("maria@exemplo.com");
	private static final PhoneNumber PHONE = PhoneNumber.of("11987654321");

	@Test
	void shouldRegisterWithANewIdAndNoVersion() {
		Customer customer = Customer.register("  Maria Silva ", CPF, EMAIL, PHONE);

		assertThat(customer.getId()).isNotNull();
		assertThat(customer.getName()).isEqualTo("Maria Silva");
		assertThat(customer.getDocument()).isEqualTo(CPF);
		assertThat(customer.getEmail()).isEqualTo(EMAIL);
		assertThat(customer.getPhone()).isEqualTo(PHONE);
		assertThat(customer.getVersion()).isNull();
		assertThat(Customer.register("Maria Silva", CPF, EMAIL, PHONE).getId()).isNotEqualTo(customer.getId());
	}

	@Test
	void shouldKeepTheStoredVersion() {
		assertThat(new Customer(ID, "Maria Silva", CPF, EMAIL, PHONE, 4L).getVersion()).isEqualTo(4L);
	}

	@Test
	void shouldRequireTheId() {
		assertThatThrownBy(() -> new Customer(null, "Maria Silva", CPF, EMAIL, PHONE, null))
			.isInstanceOf(DomainException.class)
			.hasMessage("O identificador do cliente é obrigatório.");
	}

	@ParameterizedTest
	@NullAndEmptySource
	@ValueSource(strings = "  ")
	void shouldRequireTheName(String name) {
		assertThatThrownBy(() -> new Customer(ID, name, CPF, EMAIL, PHONE, null))
			.isInstanceOf(DomainException.class)
			.hasMessage("O nome do cliente é obrigatório.");
	}

	@Test
	void shouldLimitTheNameLength() {
		assertThat(new Customer(ID, "a".repeat(150), CPF, EMAIL, PHONE, null).getName()).hasSize(150);
		assertThatThrownBy(() -> new Customer(ID, "a".repeat(151), CPF, EMAIL, PHONE, null))
			.isInstanceOf(DomainException.class)
			.hasMessage("O nome do cliente deve ter no máximo 150 caracteres.");
	}

	@Test
	void shouldRequireTheDocumentTheEmailAndThePhone() {
		assertThatThrownBy(() -> new Customer(ID, "Maria", null, EMAIL, PHONE, null))
			.isInstanceOf(DomainException.class)
			.hasMessage("O documento do cliente é obrigatório.");
		assertThatThrownBy(() -> new Customer(ID, "Maria", CPF, null, PHONE, null))
			.isInstanceOf(DomainException.class)
			.hasMessage("O e-mail é obrigatório.");
		assertThatThrownBy(() -> new Customer(ID, "Maria", CPF, EMAIL, null, null))
			.isInstanceOf(DomainException.class)
			.hasMessage("O telefone é obrigatório.");
	}

	@Test
	void shouldBeEqualById() {
		Customer customer = new Customer(ID, "Maria Silva", CPF, EMAIL, PHONE, 1L);
		Customer sameIdOtherData = new Customer(ID, "Outra", CustomerDocument.of(DocumentType.CNPJ,
				"11.222.333/0001-81"), Email.of("outra@exemplo.com"), PhoneNumber.of("1133334444"), 2L);

		assertThat(customer).isEqualTo(sameIdOtherData).hasSameHashCodeAs(sameIdOtherData);
		assertThat(customer).isNotEqualTo(Customer.register("Maria Silva", CPF, EMAIL, PHONE));
	}

}
