package com.techchallenge.autorepair.core.domain.rules;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import com.techchallenge.autorepair.core.domain.entities.InventoryItem;
import com.techchallenge.autorepair.core.domain.enums.InventoryItemType;
import com.techchallenge.autorepair.core.domain.enums.UnitOfMeasure;
import com.techchallenge.autorepair.core.domain.valueobjects.Money;
import com.techchallenge.autorepair.core.domain.valueobjects.Quantity;
import org.junit.jupiter.api.Test;

class InventoryReservationRulesTest {

	@Test
	void shouldSaveTheSameStockInTheSameOrderWhateverTheOrderOfTheLines() {
		InventoryItem first = stock(new UUID(0, 1));
		InventoryItem second = stock(new UUID(0, 2));
		InventoryItem third = stock(new UUID(0, 3));

		assertThat(InventoryReservationRules.inSavingOrder(List.of(third, first, second)))
			.containsExactly(first, second, third);
		assertThat(InventoryReservationRules.inSavingOrder(List.of(second, third, first)))
			.containsExactly(first, second, third);
	}

	@Test
	void shouldAcceptAnOrderWithoutStockToSave() {
		assertThat(InventoryReservationRules.inSavingOrder(List.of())).isEmpty();
	}

	private static InventoryItem stock(UUID id) {
		return new InventoryItem(id, "Peça " + id, null, InventoryItemType.PART, UnitOfMeasure.UNIT,
				Money.of(BigDecimal.TEN), Quantity.of(10), Quantity.of(1), 0L);
	}

}
