package com.techchallenge.autorepair.core.domain.entities;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import com.techchallenge.autorepair.core.domain.enums.InventoryItemUsageStatus;
import com.techchallenge.autorepair.core.domain.exceptions.DomainException;
import com.techchallenge.autorepair.core.domain.valueobjects.Money;
import com.techchallenge.autorepair.core.domain.valueobjects.Quantity;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

class ServiceOrderInventoryItemTest {

	private static final UUID ID = UUID.randomUUID();
	private static final UUID INVENTORY_ITEM_ID = UUID.randomUUID();
	private static final Money PRICE = Money.of(new BigDecimal("45.50"));
	private static final Quantity RESERVED = Quantity.of(new BigDecimal("4.5"));
	private static final Instant ADDED_AT = Instant.parse("2026-12-19T11:00:00Z");
	private static final Instant RESOLVED_AT = Instant.parse("2026-12-19T15:00:00Z");

	@Test
	void shouldBeReservedWhenAdded() {
		ServiceOrderInventoryItem item = reserved();

		assertThat(item.getId()).isEqualTo(ID);
		assertThat(item.getInventoryItemId()).isEqualTo(INVENTORY_ITEM_ID);
		assertThat(item.getName()).isEqualTo("Óleo 5W30");
		assertThat(item.getUnitPrice()).isEqualTo(PRICE);
		assertThat(item.getReservedQuantity()).isEqualTo(RESERVED);
		assertThat(item.getUsedQuantity()).isNull();
		assertThat(item.getUsageStatus()).isEqualTo(InventoryItemUsageStatus.RESERVED);
		assertThat(item.isReserved()).isTrue();
		assertThat(item.getAddedAt()).isEqualTo(ADDED_AT);
		assertThat(item.getResolvedAt()).isNull();
	}

	@Test
	void shouldPriceTheItemByTheReservedQuantity() {
		// 45,50 × 4,5 = 204,75
		assertThat(reserved().getReservedTotalPrice()).isEqualTo(Money.of(new BigDecimal("204.75")));
	}

	/** Preço e quantidade têm 3 casas; o total da linha volta a 3 casas, com arredondamento bancário (ADR-0015). */
	@ParameterizedTest(name = "{0} × {1} = {2}")
	@CsvSource({ "10.005, 0.5, 5.002", "10.015, 0.5, 5.008", "33.333, 0.333, 11.100", "0.001, 0.001, 0.000",
			"19.99, 2.125, 42.479" })
	void shouldRoundTheTotalOfTheLineHalfEven(String price, String quantity, String total) {
		ServiceOrderInventoryItem line = ServiceOrderTestBuilder.reservedItem("Óleo 5W30", price, quantity);

		assertThat(line.getReservedTotalPrice()).isEqualTo(Money.of(new BigDecimal(total)));
	}

	@Test
	void shouldBeUsedWithPartOfTheReservation() {
		ServiceOrderInventoryItem item = item(Quantity.of(4), InventoryItemUsageStatus.USED, RESOLVED_AT);

		assertThat(item.getUsedQuantity()).isEqualTo(Quantity.of(4));
		assertThat(item.isReserved()).isFalse();
		assertThat(item.getResolvedAt()).isEqualTo(RESOLVED_AT);
	}

	@Test
	void shouldBeReleasedWithoutUsedQuantity() {
		ServiceOrderInventoryItem item = item(null, InventoryItemUsageStatus.RELEASED, RESOLVED_AT);

		assertThat(item.getUsedQuantity()).isNull();
		assertThat(item.isReserved()).isFalse();
	}

	@Test
	void shouldBeEqualById() {
		assertThat(reserved()).isEqualTo(item(null, InventoryItemUsageStatus.RELEASED, RESOLVED_AT))
			.hasSameHashCodeAs(reserved());
	}

	@ParameterizedTest
	@NullAndEmptySource
	@ValueSource(strings = "   ")
	void shouldNotExistWithoutName(String name) {
		assertThatThrownBy(() -> new ServiceOrderInventoryItem(ID, INVENTORY_ITEM_ID, name, PRICE, RESERVED, null,
				InventoryItemUsageStatus.RESERVED, ADDED_AT, null))
			.isInstanceOf(DomainException.class)
			.hasMessage("O nome da peça/insumo na OS é obrigatório.");
	}

	@Test
	void shouldNotHaveANameLongerThanTheStockItem() {
		String name = "a".repeat(InventoryItem.NAME_MAX_LENGTH + 1);

		assertThatThrownBy(() -> new ServiceOrderInventoryItem(ID, INVENTORY_ITEM_ID, name, PRICE, RESERVED, null,
				InventoryItemUsageStatus.RESERVED, ADDED_AT, null))
			.isInstanceOf(DomainException.class)
			.hasMessage("O nome da peça/insumo na OS deve ter no máximo 120 caracteres.");
	}

	@Test
	void shouldNotReserveNothing() {
		assertThatThrownBy(() -> new ServiceOrderInventoryItem(ID, INVENTORY_ITEM_ID, "Óleo", PRICE, Quantity.zero(),
				null, InventoryItemUsageStatus.RESERVED, ADDED_AT, null))
			.isInstanceOf(DomainException.class)
			.hasMessage("A quantidade reservada para a OS deve ser maior que zero.");
		assertThatThrownBy(() -> new ServiceOrderInventoryItem(ID, INVENTORY_ITEM_ID, "Óleo", PRICE, null, null,
				InventoryItemUsageStatus.RESERVED, ADDED_AT, null))
			.isInstanceOf(DomainException.class)
			.hasMessage("A quantidade reservada para a OS deve ser maior que zero.");
	}

	@ParameterizedTest
	@EnumSource(value = InventoryItemUsageStatus.class, names = { "RESERVED", "RELEASED" })
	void shouldOnlyHaveUsedQuantityWhenUsed(InventoryItemUsageStatus status) {
		Instant resolvedAt = status == InventoryItemUsageStatus.RESERVED ? null : RESOLVED_AT;

		assertThatThrownBy(() -> item(Quantity.of(1), status, resolvedAt)).isInstanceOf(DomainException.class)
			.hasMessage("Só uma peça/insumo utilizada na OS tem quantidade usada.");
	}

	@Test
	void shouldNotBeUsedWithoutAUsedQuantity() {
		assertThatThrownBy(() -> item(null, InventoryItemUsageStatus.USED, RESOLVED_AT))
			.isInstanceOf(DomainException.class)
			.hasMessage("A quantidade usada da peça/insumo deve ser maior que zero.");
		assertThatThrownBy(() -> item(Quantity.zero(), InventoryItemUsageStatus.USED, RESOLVED_AT))
			.isInstanceOf(DomainException.class)
			.hasMessage("A quantidade usada da peça/insumo deve ser maior que zero.");
	}

	@Test
	void shouldNotUseMoreThanWasReserved() {
		assertThatThrownBy(() -> item(Quantity.of(5), InventoryItemUsageStatus.USED, RESOLVED_AT))
			.isInstanceOf(DomainException.class)
			.hasMessage("A quantidade usada não pode ser maior que a quantidade reservada para a OS.");
	}

	@Test
	void shouldNotHaveAResolutionDateWhileReserved() {
		assertThatThrownBy(() -> item(null, InventoryItemUsageStatus.RESERVED, RESOLVED_AT))
			.isInstanceOf(DomainException.class)
			.hasMessage("Uma peça/insumo ainda reservada não tem data de utilização ou liberação.");
	}

	@ParameterizedTest
	@EnumSource(value = InventoryItemUsageStatus.class, names = { "USED", "RELEASED" })
	void shouldNotBeResolvedWithoutAResolutionDate(InventoryItemUsageStatus status) {
		Quantity used = status == InventoryItemUsageStatus.USED ? Quantity.of(1) : null;

		assertThatThrownBy(() -> item(used, status, null)).isInstanceOf(DomainException.class)
			.hasMessage("A data de utilização ou liberação da peça/insumo é obrigatória.");
	}

	@Test
	void shouldNotBeResolvedBeforeBeingAdded() {
		assertThatThrownBy(() -> item(null, InventoryItemUsageStatus.RELEASED, ADDED_AT.minusSeconds(1)))
			.isInstanceOf(DomainException.class)
			.hasMessage("A data de utilização ou liberação da peça/insumo não pode ser anterior à sua inclusão na OS.");
	}

	@Test
	void shouldNotExistWithoutRequiredData() {
		assertThatThrownBy(() -> new ServiceOrderInventoryItem(null, INVENTORY_ITEM_ID, "Óleo", PRICE, RESERVED, null,
				InventoryItemUsageStatus.RESERVED, ADDED_AT, null))
			.isInstanceOf(DomainException.class)
			.hasMessage("O identificador da peça/insumo na OS é obrigatório.");
		assertThatThrownBy(() -> new ServiceOrderInventoryItem(ID, null, "Óleo", PRICE, RESERVED, null,
				InventoryItemUsageStatus.RESERVED, ADDED_AT, null))
			.isInstanceOf(DomainException.class)
			.hasMessage("A peça/insumo do estoque incluída na OS é obrigatória.");
		assertThatThrownBy(() -> new ServiceOrderInventoryItem(ID, INVENTORY_ITEM_ID, "Óleo", null, RESERVED, null,
				InventoryItemUsageStatus.RESERVED, ADDED_AT, null))
			.isInstanceOf(DomainException.class)
			.hasMessage("O preço da peça/insumo na OS é obrigatório.");
		assertThatThrownBy(() -> new ServiceOrderInventoryItem(ID, INVENTORY_ITEM_ID, "Óleo", PRICE, RESERVED, null,
				null, ADDED_AT, null))
			.isInstanceOf(DomainException.class)
			.hasMessage("A situação da peça/insumo na OS é obrigatória.");
		assertThatThrownBy(() -> new ServiceOrderInventoryItem(ID, INVENTORY_ITEM_ID, "Óleo", PRICE, RESERVED, null,
				InventoryItemUsageStatus.RESERVED, null, null))
			.isInstanceOf(DomainException.class)
			.hasMessage("A data de inclusão da peça/insumo na OS é obrigatória.");
	}

	private static ServiceOrderInventoryItem reserved() {
		return item(null, InventoryItemUsageStatus.RESERVED, null);
	}

	private static ServiceOrderInventoryItem item(Quantity used, InventoryItemUsageStatus status, Instant resolvedAt) {
		return new ServiceOrderInventoryItem(ID, INVENTORY_ITEM_ID, " Óleo 5W30 ", PRICE, RESERVED, used, status,
				ADDED_AT, resolvedAt);
	}

}
