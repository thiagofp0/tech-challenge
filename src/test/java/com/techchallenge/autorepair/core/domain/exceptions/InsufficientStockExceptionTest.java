package com.techchallenge.autorepair.core.domain.exceptions;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.UUID;

import com.techchallenge.autorepair.core.domain.valueobjects.Quantity;
import org.junit.jupiter.api.Test;

class InsufficientStockExceptionTest {

	private static final UUID ITEM_ID = UUID.randomUUID();

	@Test
	void shouldTellTheItemTheRequestedAndTheAvailableQuantities() {
		InsufficientStockException ex = new InsufficientStockException(ITEM_ID, "Filtro de óleo", Quantity.of(20),
				Quantity.zero());

		assertThat(ex).isInstanceOf(DomainException.class)
			.hasMessage("Estoque insuficiente de \"Filtro de óleo\": quantidade solicitada 20, disponível 0.");
		assertThat(ex.getInventoryItemId()).isEqualTo(ITEM_ID);
		assertThat(ex.getRequestedQuantity()).isEqualTo(Quantity.of(20));
		assertThat(ex.getAvailableQuantity()).isEqualTo(Quantity.zero());
	}

	@Test
	void shouldWriteFractionsWithADecimalComma() {
		InsufficientStockException ex = new InsufficientStockException(ITEM_ID, "Óleo 5W30",
				Quantity.of(new BigDecimal("7.001")), Quantity.of(new BigDecimal("4.5")));

		assertThat(ex).hasMessage("Estoque insuficiente de \"Óleo 5W30\": quantidade solicitada 7,001, disponível 4,5.");
	}

}
