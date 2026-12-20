package com.techchallenge.autorepair.infrastructure.mappers;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.Instant;

import com.techchallenge.autorepair.core.domain.valueobjects.Money;
import com.techchallenge.autorepair.core.domain.valueobjects.Quantity;
import org.junit.jupiter.api.Test;

class BrazilianFormatTest {

	@Test
	void shouldFormatMoneyInReaisWithUpToThreeDecimalPlaces() {
		assertThat(BrazilianFormat.money(Money.of(new BigDecimal("1234.5")))).isEqualTo("R$\u00a01.234,50");
		assertThat(BrazilianFormat.money(Money.of(new BigDecimal("0.125")))).isEqualTo("R$\u00a00,125");
	}

	@Test
	void shouldFormatQuantitiesWithoutTrailingZeros() {
		assertThat(BrazilianFormat.quantity(Quantity.of(new BigDecimal("4.500")))).isEqualTo("4,5");
		assertThat(BrazilianFormat.quantity(Quantity.of(3))).isEqualTo("3");
	}

	@Test
	void shouldFormatDatesInTheShopTimeZone() {
		assertThat(BrazilianFormat.dateTime(Instant.parse("2026-12-20T17:30:00Z"))).isEqualTo("20/12/2026 às 14:30");
	}

}
