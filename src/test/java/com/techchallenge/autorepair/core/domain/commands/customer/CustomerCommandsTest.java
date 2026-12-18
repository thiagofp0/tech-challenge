package com.techchallenge.autorepair.core.domain.commands.customer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.UUID;

import com.techchallenge.autorepair.core.domain.base.query.pagination.Pagination;
import com.techchallenge.autorepair.core.domain.enums.DocumentType;
import com.techchallenge.autorepair.core.domain.exceptions.DomainException;
import com.techchallenge.autorepair.core.domain.valueobjects.CustomerDocument;
import com.techchallenge.autorepair.core.domain.valueobjects.Email;
import com.techchallenge.autorepair.core.domain.valueobjects.PhoneNumber;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

/** Regras de construção dos comandos do cliente (ADR-0017, ADR-0019). */
class CustomerCommandsTest {

	private static final UUID ID = UUID.randomUUID();
	private static final CustomerDocument CPF = CustomerDocument.of(DocumentType.CPF, "52998224725");
	private static final Email EMAIL = Email.of("maria@exemplo.com");
	private static final PhoneNumber PHONE = PhoneNumber.of("11987654321");

	@Nested
	class RegisterCustomer {

		@Test
		void shouldTrimTheName() {
			RegisterCustomerCommand command = new RegisterCustomerCommand("  Maria Silva ", CPF, EMAIL, PHONE);

			assertThat(command.name()).isEqualTo("Maria Silva");
			assertThat(command.document()).isEqualTo(CPF);
			assertThat(command.email()).isEqualTo(EMAIL);
			assertThat(command.phone()).isEqualTo(PHONE);
		}

		@ParameterizedTest
		@NullAndEmptySource
		@ValueSource(strings = "  ")
		void shouldRequireTheName(String name) {
			assertThatThrownBy(() -> new RegisterCustomerCommand(name, CPF, EMAIL, PHONE))
				.isInstanceOf(DomainException.class)
				.hasMessage("O nome do cliente é obrigatório.");
		}

		@Test
		void shouldLimitTheNameLength() {
			assertThat(new RegisterCustomerCommand(" " + "a".repeat(150) + " ", CPF, EMAIL, PHONE).name()).hasSize(150);
			assertThatThrownBy(() -> new RegisterCustomerCommand("a".repeat(151), CPF, EMAIL, PHONE))
				.isInstanceOf(DomainException.class)
				.hasMessage("O nome do cliente deve ter no máximo 150 caracteres.");
		}

		@Test
		void shouldRequireTheDocumentTheEmailAndThePhone() {
			assertThatThrownBy(() -> new RegisterCustomerCommand("Maria", null, EMAIL, PHONE))
				.isInstanceOf(DomainException.class)
				.hasMessage("O documento do cliente é obrigatório.");
			assertThatThrownBy(() -> new RegisterCustomerCommand("Maria", CPF, null, PHONE))
				.isInstanceOf(DomainException.class)
				.hasMessage("O e-mail é obrigatório.");
			assertThatThrownBy(() -> new RegisterCustomerCommand("Maria", CPF, EMAIL, null))
				.isInstanceOf(DomainException.class)
				.hasMessage("O telefone é obrigatório.");
		}

	}

	@Nested
	class ChangeCustomerDetails {

		@Test
		void shouldKeepTheValuesWithTheTrimmedName() {
			ChangeCustomerDetailsCommand command = new ChangeCustomerDetailsCommand(ID, " Maria ", CPF, EMAIL, PHONE);

			assertThat(command.customerId()).isEqualTo(ID);
			assertThat(command.name()).isEqualTo("Maria");
			assertThat(command.document()).isEqualTo(CPF);
		}

		@Test
		void shouldApplyTheSameRulesAsTheRegistration() {
			assertThatThrownBy(() -> new ChangeCustomerDetailsCommand(null, "Maria", CPF, EMAIL, PHONE))
				.isInstanceOf(DomainException.class)
				.hasMessage("O identificador do cliente é obrigatório.");
			assertThatThrownBy(() -> new ChangeCustomerDetailsCommand(ID, " ", CPF, EMAIL, PHONE))
				.isInstanceOf(DomainException.class)
				.hasMessage("O nome do cliente é obrigatório.");
			assertThatThrownBy(() -> new ChangeCustomerDetailsCommand(ID, "Maria", null, EMAIL, PHONE))
				.isInstanceOf(DomainException.class)
				.hasMessage("O documento do cliente é obrigatório.");
		}

	}

	@Nested
	class CommandsById {

		@Test
		void shouldRequireTheId() {
			assertThat(new ViewCustomerDetailsCommand(ID).customerId()).isEqualTo(ID);
			assertThat(new DeleteCustomerCommand(ID).customerId()).isEqualTo(ID);
			assertThatThrownBy(() -> new ViewCustomerDetailsCommand(null))
				.isInstanceOf(DomainException.class)
				.hasMessage("O identificador do cliente é obrigatório.");
			assertThatThrownBy(() -> new DeleteCustomerCommand(null))
				.isInstanceOf(DomainException.class)
				.hasMessage("O identificador do cliente é obrigatório.");
		}

	}

	@Nested
	class SearchCustomers {

		@Test
		void shouldTrimTheNameAndKeepTheDocument() {
			SearchCustomersCommand command = new SearchCustomersCommand(" Maria ", CPF, Pagination.firstPage());

			assertThat(command.nameContains()).isEqualTo("Maria");
			assertThat(command.document()).isEqualTo(CPF);
			assertThat(command.pagination()).isEqualTo(Pagination.firstPage());
		}

		@ParameterizedTest
		@NullAndEmptySource
		@ValueSource(strings = "  ")
		void shouldTreatABlankNameAsNoFilter(String name) {
			SearchCustomersCommand command = new SearchCustomersCommand(name, null, Pagination.firstPage());

			assertThat(command.nameContains()).isNull();
			assertThat(command.document()).isNull();
		}

		@Test
		void shouldLimitTheNameLength() {
			assertThatThrownBy(() -> new SearchCustomersCommand("a".repeat(151), null, Pagination.firstPage()))
				.isInstanceOf(DomainException.class)
				.hasMessage("O trecho do nome pesquisado deve ter no máximo 150 caracteres.");
		}

		@Test
		void shouldRequireThePagination() {
			assertThatThrownBy(() -> new SearchCustomersCommand(null, CPF, null))
				.isInstanceOf(DomainException.class)
				.hasMessage("A paginação é obrigatória.");
		}

	}

}
