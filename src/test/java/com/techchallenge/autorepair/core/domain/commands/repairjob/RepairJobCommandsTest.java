package com.techchallenge.autorepair.core.domain.commands.repairjob;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.util.UUID;

import com.techchallenge.autorepair.core.domain.base.query.pagination.Pagination;
import com.techchallenge.autorepair.core.domain.exceptions.DomainException;
import com.techchallenge.autorepair.core.domain.valueobjects.Money;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

/** Regras de construção dos comandos do serviço do catálogo (ADR-0017, ADR-0019). */
class RepairJobCommandsTest {

	private static final UUID ID = UUID.randomUUID();
	private static final Money PRICE = Money.of(new BigDecimal("150"));

	@Nested
	class RegisterRepairJob {

		@Test
		void shouldNormalizeNameAndDescription() {
			RegisterRepairJobCommand command = new RegisterRepairJobCommand("  Troca de óleo ", "  ", PRICE);

			assertThat(command.name()).isEqualTo("Troca de óleo");
			assertThat(command.description()).isNull();
			assertThat(command.price()).isEqualTo(PRICE);
		}

		@Test
		void shouldKeepTheTrimmedDescription() {
			assertThat(new RegisterRepairJobCommand("Alinhamento", " Dois eixos ", PRICE).description())
				.isEqualTo("Dois eixos");
		}

		@ParameterizedTest
		@NullAndEmptySource
		@ValueSource(strings = "  ")
		void shouldRequireTheName(String name) {
			assertThatThrownBy(() -> new RegisterRepairJobCommand(name, null, PRICE))
				.isInstanceOf(DomainException.class)
				.hasMessage("O nome do serviço é obrigatório.");
		}

		@Test
		void shouldLimitTheNameLength() {
			assertThat(new RegisterRepairJobCommand(" " + "a".repeat(120) + " ", null, PRICE).name()).hasSize(120);
			assertThatThrownBy(() -> new RegisterRepairJobCommand("a".repeat(121), null, PRICE))
				.isInstanceOf(DomainException.class)
				.hasMessage("O nome do serviço deve ter no máximo 120 caracteres.");
		}

		@Test
		void shouldRequireThePrice() {
			assertThatThrownBy(() -> new RegisterRepairJobCommand("Alinhamento", null, null))
				.isInstanceOf(DomainException.class)
				.hasMessage("O preço do serviço é obrigatório.");
		}

	}

	@Nested
	class ChangeRepairJobDetails {

		@Test
		void shouldNormalizeNameAndDescription() {
			ChangeRepairJobDetailsCommand command = new ChangeRepairJobDetailsCommand(ID, " Balanceamento ",
					" Quatro rodas ", PRICE);

			assertThat(command.repairJobId()).isEqualTo(ID);
			assertThat(command.name()).isEqualTo("Balanceamento");
			assertThat(command.description()).isEqualTo("Quatro rodas");
		}

		@Test
		void shouldRequireTheId() {
			assertThatThrownBy(() -> new ChangeRepairJobDetailsCommand(null, "Balanceamento", null, PRICE))
				.isInstanceOf(DomainException.class)
				.hasMessage("O identificador do serviço é obrigatório.");
		}

		@Test
		void shouldApplyTheSameRulesAsTheRegistration() {
			assertThatThrownBy(() -> new ChangeRepairJobDetailsCommand(ID, " ", null, PRICE))
				.isInstanceOf(DomainException.class)
				.hasMessage("O nome do serviço é obrigatório.");
			assertThatThrownBy(() -> new ChangeRepairJobDetailsCommand(ID, "Balanceamento", null, null))
				.isInstanceOf(DomainException.class)
				.hasMessage("O preço do serviço é obrigatório.");
		}

	}

	@Nested
	class CommandsById {

		@Test
		void shouldKeepTheId() {
			assertThat(new ViewRepairJobDetailsCommand(ID).repairJobId()).isEqualTo(ID);
			assertThat(new DeleteRepairJobCommand(ID).repairJobId()).isEqualTo(ID);
			assertThat(new ActivateRepairJobCommand(ID).repairJobId()).isEqualTo(ID);
		}

		@Test
		void shouldRequireTheId() {
			assertThatThrownBy(() -> new ViewRepairJobDetailsCommand(null)).isInstanceOf(DomainException.class)
				.hasMessage("O identificador do serviço é obrigatório.");
			assertThatThrownBy(() -> new DeleteRepairJobCommand(null)).isInstanceOf(DomainException.class)
				.hasMessage("O identificador do serviço é obrigatório.");
			assertThatThrownBy(() -> new ActivateRepairJobCommand(null)).isInstanceOf(DomainException.class)
				.hasMessage("O identificador do serviço é obrigatório.");
		}

	}

	@Nested
	class SearchRepairJobs {

		@ParameterizedTest
		@NullAndEmptySource
		@ValueSource(strings = "  ")
		void shouldTreatBlankNameAsNoFilter(String nameContains) {
			assertThat(new SearchRepairJobsCommand(nameContains, null, Pagination.firstPage()).nameContains())
				.isNull();
		}

		@Test
		void shouldKeepTheFilters() {
			SearchRepairJobsCommand command = new SearchRepairJobsCommand("  óleo ", false, new Pagination(2, 10));

			assertThat(command.nameContains()).isEqualTo("óleo");
			assertThat(command.active()).isFalse();
			assertThat(command.pagination()).isEqualTo(new Pagination(2, 10));
		}

		@Test
		void shouldLimitTheNameLength() {
			assertThatThrownBy(() -> new SearchRepairJobsCommand("a".repeat(121), null, Pagination.firstPage()))
				.isInstanceOf(DomainException.class)
				.hasMessage("O trecho do nome pesquisado deve ter no máximo 120 caracteres.");
		}

		@Test
		void shouldRequireThePagination() {
			assertThatThrownBy(() -> new SearchRepairJobsCommand(null, true, null)).isInstanceOf(DomainException.class)
				.hasMessage("A paginação é obrigatória.");
		}

	}

}
