package com.techchallenge.autorepair.core.domain.commands.inventoryitem;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.util.UUID;

import com.techchallenge.autorepair.core.domain.base.query.pagination.Pagination;
import com.techchallenge.autorepair.core.domain.enums.InventoryItemType;
import com.techchallenge.autorepair.core.domain.enums.UnitOfMeasure;
import com.techchallenge.autorepair.core.domain.exceptions.DomainException;
import com.techchallenge.autorepair.core.domain.valueobjects.Money;
import com.techchallenge.autorepair.core.domain.valueobjects.Quantity;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

/** Regras de construção dos comandos de peça/insumo (ADR-0017, ADR-0019). */
class InventoryItemCommandsTest {

	private static final UUID ID = UUID.randomUUID();
	private static final Money PRICE = Money.of(new BigDecimal("12.5"));

	@Nested
	class RegisterInventoryItem {

		@Test
		void shouldNormalizeNameAndDescription() {
			RegisterInventoryItemCommand command = new RegisterInventoryItemCommand("  Filtro de óleo ", "  ",
					InventoryItemType.PART, UnitOfMeasure.UNIT, PRICE);

			assertThat(command.name()).isEqualTo("Filtro de óleo");
			assertThat(command.description()).isNull();
		}

		@Test
		void shouldKeepTheTrimmedDescription() {
			assertThat(new RegisterInventoryItemCommand("Óleo", " 5W30 sintético ", InventoryItemType.SUPPLY,
					UnitOfMeasure.LITER, PRICE).description()).isEqualTo("5W30 sintético");
		}

		@ParameterizedTest
		@NullAndEmptySource
		@ValueSource(strings = "  ")
		void shouldRequireTheName(String name) {
			assertThatThrownBy(() -> new RegisterInventoryItemCommand(name, null, InventoryItemType.PART,
					UnitOfMeasure.UNIT, PRICE))
				.isInstanceOf(DomainException.class)
				.hasMessage("O nome da peça/insumo é obrigatório.");
		}

		@Test
		void shouldLimitTheNameLength() {
			assertThat(new RegisterInventoryItemCommand(" " + "a".repeat(120) + " ", null, InventoryItemType.PART,
					UnitOfMeasure.UNIT, PRICE).name()).hasSize(120);
			assertThatThrownBy(() -> new RegisterInventoryItemCommand("a".repeat(121), null, InventoryItemType.PART,
					UnitOfMeasure.UNIT, PRICE))
				.isInstanceOf(DomainException.class)
				.hasMessage("O nome da peça/insumo deve ter no máximo 120 caracteres.");
		}

		@Test
		void shouldRequireTypeUnitAndPrice() {
			assertThatThrownBy(() -> new RegisterInventoryItemCommand("Filtro", null, null, UnitOfMeasure.UNIT, PRICE))
				.isInstanceOf(DomainException.class)
				.hasMessage("O tipo da peça/insumo é obrigatório.");
			assertThatThrownBy(
					() -> new RegisterInventoryItemCommand("Filtro", null, InventoryItemType.PART, null, PRICE))
				.isInstanceOf(DomainException.class)
				.hasMessage("A unidade de medida da peça/insumo é obrigatória.");
			assertThatThrownBy(() -> new RegisterInventoryItemCommand("Filtro", null, InventoryItemType.PART,
					UnitOfMeasure.UNIT, null))
				.isInstanceOf(DomainException.class)
				.hasMessage("O preço unitário da peça/insumo é obrigatório.");
		}

	}

	@Nested
	class ChangeInventoryItemDetails {

		@Test
		void shouldNormalizeNameAndDescription() {
			ChangeInventoryItemDetailsCommand command = new ChangeInventoryItemDetailsCommand(ID, " Óleo ", " Novo ",
					InventoryItemType.SUPPLY, UnitOfMeasure.LITER, PRICE);

			assertThat(command.inventoryItemId()).isEqualTo(ID);
			assertThat(command.name()).isEqualTo("Óleo");
			assertThat(command.description()).isEqualTo("Novo");
		}

		@Test
		void shouldRequireTheItem() {
			assertThatThrownBy(() -> new ChangeInventoryItemDetailsCommand(null, "Óleo", null,
					InventoryItemType.SUPPLY, UnitOfMeasure.LITER, PRICE))
				.isInstanceOf(DomainException.class)
				.hasMessage("O identificador da peça/insumo é obrigatório.");
		}

		@Test
		void shouldApplyTheSameRulesAsTheRegistration() {
			assertThatThrownBy(() -> new ChangeInventoryItemDetailsCommand(ID, " ", null, InventoryItemType.SUPPLY,
					UnitOfMeasure.LITER, PRICE))
				.isInstanceOf(DomainException.class)
				.hasMessage("O nome da peça/insumo é obrigatório.");
			assertThatThrownBy(() -> new ChangeInventoryItemDetailsCommand(ID, "a".repeat(121), null,
					InventoryItemType.SUPPLY, UnitOfMeasure.LITER, PRICE))
				.isInstanceOf(DomainException.class)
				.hasMessage("O nome da peça/insumo deve ter no máximo 120 caracteres.");
			assertThatThrownBy(() -> new ChangeInventoryItemDetailsCommand(ID, "Óleo", null, null,
					UnitOfMeasure.LITER, PRICE))
				.isInstanceOf(DomainException.class)
				.hasMessage("O tipo da peça/insumo é obrigatório.");
			assertThatThrownBy(() -> new ChangeInventoryItemDetailsCommand(ID, "Óleo", null,
					InventoryItemType.SUPPLY, null, PRICE))
				.isInstanceOf(DomainException.class)
				.hasMessage("A unidade de medida da peça/insumo é obrigatória.");
			assertThatThrownBy(() -> new ChangeInventoryItemDetailsCommand(ID, "Óleo", null,
					InventoryItemType.SUPPLY, UnitOfMeasure.LITER, null))
				.isInstanceOf(DomainException.class)
				.hasMessage("O preço unitário da peça/insumo é obrigatório.");
		}

	}

	@Nested
	class AddStock {

		@Test
		void shouldAcceptAPositiveQuantity() {
			AddStockCommand command = new AddStockCommand(ID, Quantity.of(new BigDecimal("0.001")));

			assertThat(command.quantity()).isEqualTo(Quantity.of(new BigDecimal("0.001")));
		}

		@Test
		void shouldRequireAPositiveQuantity() {
			assertThatThrownBy(() -> new AddStockCommand(ID, Quantity.zero())).isInstanceOf(DomainException.class)
				.hasMessage("A quantidade da entrada de estoque deve ser maior que zero.");
			assertThatThrownBy(() -> new AddStockCommand(ID, null)).isInstanceOf(DomainException.class)
				.hasMessage("A quantidade da entrada de estoque deve ser maior que zero.");
		}

		@Test
		void shouldRequireTheItem() {
			assertThatThrownBy(() -> new AddStockCommand(null, Quantity.of(1))).isInstanceOf(DomainException.class)
				.hasMessage("O identificador da peça/insumo é obrigatório.");
		}

	}

	@Nested
	class ViewAndDelete {

		@Test
		void shouldRequireTheItem() {
			assertThat(new ViewInventoryItemDetailsCommand(ID).inventoryItemId()).isEqualTo(ID);
			assertThat(new DeleteInventoryItemCommand(ID).inventoryItemId()).isEqualTo(ID);
			assertThatThrownBy(() -> new ViewInventoryItemDetailsCommand(null)).isInstanceOf(DomainException.class)
				.hasMessage("O identificador da peça/insumo é obrigatório.");
			assertThatThrownBy(() -> new DeleteInventoryItemCommand(null)).isInstanceOf(DomainException.class)
				.hasMessage("O identificador da peça/insumo é obrigatório.");
		}

	}

	@Nested
	class SearchInventoryItems {

		@Test
		void shouldAcceptNoFilters() {
			SearchInventoryItemsCommand command = new SearchInventoryItemsCommand(null, null, Pagination.firstPage());

			assertThat(command.type()).isNull();
			assertThat(command.nameContains()).isNull();
		}

		@ParameterizedTest
		@ValueSource(strings = { "", "   " })
		void shouldTreatBlankNameAsNoFilter(String nameContains) {
			assertThat(new SearchInventoryItemsCommand(null, nameContains, Pagination.firstPage()).nameContains())
				.isNull();
		}

		@Test
		void shouldTrimTheNameFilter() {
			SearchInventoryItemsCommand command = new SearchInventoryItemsCommand(InventoryItemType.PART, " filtro ",
					new Pagination(1, 10));

			assertThat(command.type()).isEqualTo(InventoryItemType.PART);
			assertThat(command.nameContains()).isEqualTo("filtro");
		}

		@Test
		void shouldLimitTheNameFilterLength() {
			assertThatThrownBy(() -> new SearchInventoryItemsCommand(null, "a".repeat(121), Pagination.firstPage()))
				.isInstanceOf(DomainException.class)
				.hasMessage("O trecho do nome pesquisado deve ter no máximo 120 caracteres.");
		}

		@Test
		void shouldRequireThePagination() {
			assertThatThrownBy(() -> new SearchInventoryItemsCommand(null, null, null))
				.isInstanceOf(DomainException.class)
				.hasMessage("A paginação é obrigatória.");
		}

	}

}
