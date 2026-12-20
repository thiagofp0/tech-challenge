package com.techchallenge.autorepair.core.domain.commands.serviceorder;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.techchallenge.autorepair.core.domain.enums.DocumentType;
import com.techchallenge.autorepair.core.domain.exceptions.DomainException;
import com.techchallenge.autorepair.core.domain.valueobjects.CustomerDocument;
import com.techchallenge.autorepair.core.domain.valueobjects.LicensePlate;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

/** Regras de construção dos comandos da ordem de serviço (ADR-0017, ADR-0019). */
class ServiceOrderCommandsTest {

	private static final CustomerDocument DOCUMENT = CustomerDocument.of(DocumentType.CPF, "52998224725");
	private static final LicensePlate PLATE = LicensePlate.of("ABC1D23");

	@Nested
	class OpenServiceOrder {

		@Test
		void shouldKeepTheDocumentThePlateAndTheTrimmedNotes() {
			OpenServiceOrderCommand command = new OpenServiceOrderCommand(DOCUMENT, PLATE, "  Barulho ao frear  ");

			assertThat(command.customerDocument()).isEqualTo(DOCUMENT);
			assertThat(command.licensePlate()).isEqualTo(PLATE);
			assertThat(command.notes()).isEqualTo("Barulho ao frear");
		}

		@ParameterizedTest
		@NullAndEmptySource
		@ValueSource(strings = "   ")
		void shouldTreatBlankNotesAsAbsent(String notes) {
			assertThat(new OpenServiceOrderCommand(DOCUMENT, PLATE, notes).notes()).isNull();
		}

		@Test
		void shouldRequireTheCustomerDocument() {
			assertThatThrownBy(() -> new OpenServiceOrderCommand(null, PLATE, null))
				.isInstanceOf(DomainException.class)
				.hasMessage("O documento do cliente é obrigatório.");
		}

		@Test
		void shouldRequireTheLicensePlate() {
			assertThatThrownBy(() -> new OpenServiceOrderCommand(DOCUMENT, null, null))
				.isInstanceOf(DomainException.class)
				.hasMessage("A placa do veículo é obrigatória.");
		}

		@Test
		void shouldLimitTheNotesLength() {
			assertThat(new OpenServiceOrderCommand(DOCUMENT, PLATE, "n".repeat(2000)).notes()).hasSize(2000);
			assertThatThrownBy(() -> new OpenServiceOrderCommand(DOCUMENT, PLATE, "n".repeat(2001)))
				.isInstanceOf(DomainException.class)
				.hasMessage("As observações da OS devem ter no máximo 2000 caracteres.");
		}

	}

}
