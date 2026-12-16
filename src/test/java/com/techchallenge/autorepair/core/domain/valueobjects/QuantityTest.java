package com.techchallenge.autorepair.core.domain.valueobjects;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;

import com.techchallenge.autorepair.core.domain.exceptions.DomainException;
import org.junit.jupiter.api.Test;

class QuantityTest {

	@Test
	void shouldKeepThreeDecimalPlaces() {
		assertThat(Quantity.of(new BigDecimal("1.5")).value()).hasToString("1.500");
	}

	@Test
	void shouldBeEqualWhenSameValueWithDifferentScale() {
		assertThat(Quantity.of(2)).isEqualTo(Quantity.of(new BigDecimal("2.000")))
			.hasSameHashCodeAs(Quantity.of(new BigDecimal("2.000")));
	}

	@Test
	void shouldAcceptTrailingZerosBeyondThreeDecimalPlaces() {
		assertThat(Quantity.of(new BigDecimal("1.25000"))).isEqualTo(Quantity.of(new BigDecimal("1.25")));
	}

	@Test
	void shouldNotAcceptNull() {
		assertThatThrownBy(() -> Quantity.of((BigDecimal) null)).isInstanceOf(DomainException.class)
			.hasMessage("A quantidade é obrigatória.");
	}

	@Test
	void shouldNotAcceptNegativeValue() {
		assertThatThrownBy(() -> Quantity.of(new BigDecimal("-0.001"))).isInstanceOf(DomainException.class)
			.hasMessage("A quantidade não pode ser negativa.");
	}

	@Test
	void shouldNotRoundMoreThanThreeDecimalPlaces() {
		assertThatThrownBy(() -> Quantity.of(new BigDecimal("1.0001"))).isInstanceOf(DomainException.class)
			.hasMessage("A quantidade deve ter no máximo 3 casas decimais.");
	}

	@Test
	void shouldNotExceedTheColumnPrecision() {
		assertThat(Quantity.of(new BigDecimal("9999999.999")).value()).hasToString("9999999.999");
		assertThatThrownBy(() -> Quantity.of(10_000_000)).isInstanceOf(DomainException.class)
			.hasMessage("A quantidade deve ser menor que 10000000.");
	}

	@Test
	void shouldAddAndSubtract() {
		assertThat(Quantity.of(2).plus(Quantity.of(new BigDecimal("0.5")))).isEqualTo(Quantity.of(new BigDecimal("2.5")));
		assertThat(Quantity.of(2).minus(Quantity.of(2))).isEqualTo(Quantity.zero());
	}

	@Test
	void shouldNotSubtractMoreThanTheOriginalQuantity() {
		assertThatThrownBy(() -> Quantity.of(1).minus(Quantity.of(2))).isInstanceOf(DomainException.class)
			.hasMessage("A quantidade subtraída não pode ser maior que a quantidade original.");
	}

	@Test
	void shouldNotOperateWithNull() {
		assertThatThrownBy(() -> Quantity.of(1).plus(null)).isInstanceOf(DomainException.class)
			.hasMessage("A quantidade é obrigatória.");
		assertThatThrownBy(() -> Quantity.of(1).minus(null)).isInstanceOf(DomainException.class);
		assertThatThrownBy(() -> Quantity.of(1).isLessThan(null)).isInstanceOf(DomainException.class);
	}

	@Test
	void shouldTellWhetherItIsZeroWholeOrLess() {
		assertThat(Quantity.zero().isZero()).isTrue();
		assertThat(Quantity.of(1).isZero()).isFalse();
		assertThat(Quantity.of(new BigDecimal("3.000")).isWhole()).isTrue();
		assertThat(Quantity.of(new BigDecimal("3.010")).isWhole()).isFalse();
		assertThat(Quantity.of(1).isLessThan(Quantity.of(2))).isTrue();
		assertThat(Quantity.of(2).isLessThan(Quantity.of(2))).isFalse();
	}

}
