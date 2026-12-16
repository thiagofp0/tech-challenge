package com.techchallenge.autorepair.core.domain.entities;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.util.UUID;

import com.techchallenge.autorepair.core.domain.enums.InventoryItemType;
import com.techchallenge.autorepair.core.domain.enums.UnitOfMeasure;
import com.techchallenge.autorepair.core.domain.exceptions.DomainException;
import com.techchallenge.autorepair.core.domain.valueobjects.Money;
import com.techchallenge.autorepair.core.domain.valueobjects.Quantity;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

class InventoryItemTest {

	private static final Money PRICE = Money.of(new BigDecimal("39.90"));
	private static final UUID ID = UUID.randomUUID();

	@Test
	void shouldRegisterWithoutStock() {
		InventoryItem item = InventoryItem.register("  Filtro de óleo  ", "  Para motores 1.0  ",
				InventoryItemType.PART, UnitOfMeasure.UNIT, PRICE);

		assertThat(item.getId()).isNotNull();
		assertThat(item.getName()).isEqualTo("Filtro de óleo");
		assertThat(item.getDescription()).isEqualTo("Para motores 1.0");
		assertThat(item.getType()).isEqualTo(InventoryItemType.PART);
		assertThat(item.getUnitOfMeasure()).isEqualTo(UnitOfMeasure.UNIT);
		assertThat(item.getUnitPrice()).isEqualTo(PRICE);
		assertThat(item.getOnHandQuantity()).isEqualTo(Quantity.zero());
		assertThat(item.getReservedQuantity()).isEqualTo(Quantity.zero());
		assertThat(item.getAvailableQuantity()).isEqualTo(Quantity.zero());
		assertThat(item.hasStock()).isFalse();
		assertThat(item.getVersion()).isNull();
	}

	@Test
	void shouldRegisterEachItemWithItsOwnId() {
		assertThat(oilFilter().getId()).isNotEqualTo(oilFilter().getId());
	}

	@ParameterizedTest
	@NullAndEmptySource
	@ValueSource(strings = "   ")
	void shouldTreatBlankDescriptionAsAbsent(String description) {
		assertThat(InventoryItem.register("Óleo 5W30", description, InventoryItemType.SUPPLY, UnitOfMeasure.LITER,
				PRICE).getDescription()).isNull();
	}

	@ParameterizedTest
	@NullAndEmptySource
	@ValueSource(strings = "   ")
	void shouldNotExistWithoutName(String name) {
		assertThatThrownBy(() -> InventoryItem.register(name, null, InventoryItemType.PART, UnitOfMeasure.UNIT, PRICE))
			.isInstanceOf(DomainException.class)
			.hasMessage("O nome da peça/insumo é obrigatório.");
	}

	@Test
	void shouldNotExistWithNameLongerThanTheLimit() {
		assertThat(InventoryItem.register("a".repeat(120), null, InventoryItemType.PART, UnitOfMeasure.UNIT, PRICE)
			.getName()).hasSize(120);
		assertThatThrownBy(() -> InventoryItem.register("a".repeat(121), null, InventoryItemType.PART,
				UnitOfMeasure.UNIT, PRICE))
			.isInstanceOf(DomainException.class)
			.hasMessage("O nome da peça/insumo deve ter no máximo 120 caracteres.");
	}

	@Test
	void shouldNotExistWithoutTypeUnitOrPrice() {
		assertThatThrownBy(() -> InventoryItem.register("Filtro", null, null, UnitOfMeasure.UNIT, PRICE))
			.isInstanceOf(DomainException.class)
			.hasMessage("O tipo da peça/insumo é obrigatório.");
		assertThatThrownBy(() -> InventoryItem.register("Filtro", null, InventoryItemType.PART, null, PRICE))
			.isInstanceOf(DomainException.class)
			.hasMessage("A unidade de medida da peça/insumo é obrigatória.");
		assertThatThrownBy(() -> InventoryItem.register("Filtro", null, InventoryItemType.PART, UnitOfMeasure.UNIT,
				null))
			.isInstanceOf(DomainException.class)
			.hasMessage("O preço unitário da peça/insumo é obrigatório.");
	}

	@Test
	void shouldBuildAnItemWithStock() {
		InventoryItem item = item(UnitOfMeasure.LITER, "10.5", "2.25");

		assertThat(item.getId()).isEqualTo(ID);
		assertThat(item.getVersion()).isEqualTo(3L);
		assertThat(item.getAvailableQuantity()).isEqualTo(Quantity.of(new BigDecimal("8.25")));
		assertThat(item.hasReservations()).isTrue();
		assertThat(item.hasStock()).isTrue();
	}

	@Test
	void shouldHaveStockWhenOnlyOnHand() {
		InventoryItem item = item(UnitOfMeasure.UNIT, "4", "0");

		assertThat(item.hasStock()).isTrue();
		assertThat(item.hasReservations()).isFalse();
	}

	@Test
	void shouldNotExistWithoutIdOrQuantities() {
		assertThatThrownBy(() -> new InventoryItem(null, "Filtro", null, InventoryItemType.PART, UnitOfMeasure.UNIT,
				PRICE, Quantity.zero(), Quantity.zero(), 0L))
			.isInstanceOf(DomainException.class)
			.hasMessage("O identificador da peça/insumo é obrigatório.");
		assertThatThrownBy(() -> new InventoryItem(ID, "Filtro", null, InventoryItemType.PART, UnitOfMeasure.UNIT,
				PRICE, null, Quantity.zero(), 0L))
			.isInstanceOf(DomainException.class)
			.hasMessage("A quantidade em mãos é obrigatória.");
		assertThatThrownBy(() -> new InventoryItem(ID, "Filtro", null, InventoryItemType.PART, UnitOfMeasure.UNIT,
				PRICE, Quantity.zero(), null, 0L))
			.isInstanceOf(DomainException.class)
			.hasMessage("A quantidade reservada é obrigatória.");
	}

	@Test
	void shouldNotHaveMoreReservedThanOnHand() {
		assertThatThrownBy(() -> item(UnitOfMeasure.UNIT, "2", "3"))
			.isInstanceOf(DomainException.class)
			.hasMessage("A quantidade reservada não pode ser maior que a quantidade em mãos.");
	}

	@Test
	void shouldNotHaveFractionalQuantitiesWhenControlledByUnit() {
		assertThatThrownBy(() -> item(UnitOfMeasure.UNIT, "2.5", "0"))
			.isInstanceOf(DomainException.class)
			.hasMessage("Itens controlados por unidade só aceitam quantidades inteiras.");
		assertThatThrownBy(() -> item(UnitOfMeasure.UNIT, "3", "0.5"))
			.isInstanceOf(DomainException.class)
			.hasMessage("Itens controlados por unidade só aceitam quantidades inteiras.");
	}

	@Test
	void shouldAcceptFractionalQuantitiesWhenNotControlledByUnit() {
		assertThat(item(UnitOfMeasure.KILOGRAM, "2.5", "0.5").getAvailableQuantity()).isEqualTo(Quantity.of(2));
	}

	@Test
	void shouldBeEqualById() {
		InventoryItem stored = item(UnitOfMeasure.UNIT, "1", "0");
		InventoryItem sameIdOtherData = new InventoryItem(ID, "Outro", null, InventoryItemType.SUPPLY,
				UnitOfMeasure.LITER, PRICE, Quantity.zero(), Quantity.zero(), 9L);

		assertThat(stored).isEqualTo(sameIdOtherData).hasSameHashCodeAs(sameIdOtherData);
		assertThat(stored).isNotEqualTo(oilFilter());
	}

	private static InventoryItem oilFilter() {
		return InventoryItem.register("Filtro de óleo", null, InventoryItemType.PART, UnitOfMeasure.UNIT, PRICE);
	}

	private static InventoryItem item(UnitOfMeasure unit, String onHand, String reserved) {
		return new InventoryItem(ID, "Óleo 5W30", null, InventoryItemType.SUPPLY, unit, PRICE,
				Quantity.of(new BigDecimal(onHand)), Quantity.of(new BigDecimal(reserved)), 3L);
	}

}
