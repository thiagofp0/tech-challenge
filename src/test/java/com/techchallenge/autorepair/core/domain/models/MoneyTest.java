package com.techchallenge.autorepair.core.domain.models;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.util.Currency;

import com.techchallenge.autorepair.core.domain.exceptions.DomainException;
import org.junit.jupiter.api.Test;

class MoneyTest {

	private static final Currency BRL = Currency.getInstance("BRL");
	private static final Currency USD = Currency.getInstance("USD");

	@Test
	void shouldUseRealAsDefaultCurrency() {
		assertThat(Money.of(new BigDecimal("10")).currency()).isEqualTo(BRL);
	}

	@Test
	void shouldKeepThreeDecimalPlaces() {
		assertThat(Money.of(new BigDecimal("10.5")).amount()).isEqualByComparingTo("10.500")
				.hasToString("10.500");
	}

	@Test
	void shouldRoundHalfEven() {
		assertThat(Money.of(new BigDecimal("1.0005")).amount()).hasToString("1.000");
		assertThat(Money.of(new BigDecimal("1.0015")).amount()).hasToString("1.002");
		assertThat(Money.of(new BigDecimal("1.00051")).amount()).hasToString("1.001");
	}

	@Test
	void shouldBeEqualWhenSameValueWithDifferentScale() {
		assertThat(Money.of(new BigDecimal("10"))).isEqualTo(Money.of(new BigDecimal("10.000")));
	}

	@Test
	void shouldNotBeEqualWhenCurrenciesDiffer() {
		assertThat(Money.of(BigDecimal.TEN, BRL)).isNotEqualTo(Money.of(BigDecimal.TEN, USD));
	}

	@Test
	void shouldCreateZero() {
		assertThat(Money.zero(USD)).isEqualTo(Money.of(BigDecimal.ZERO, USD));
	}

	@Test
	void shouldNotAcceptNegativeAmount() {
		assertThatThrownBy(() -> Money.of(new BigDecimal("-0.01")))
				.isInstanceOf(DomainException.class)
				.hasMessage("O valor não pode ser negativo.");
	}

	@Test
	void shouldRequireAmount() {
		assertThatThrownBy(() -> Money.of(null))
				.isInstanceOf(DomainException.class)
				.hasMessage("O valor é obrigatório.");
	}

	@Test
	void shouldRequireCurrency() {
		assertThatThrownBy(() -> Money.of(BigDecimal.ONE, null))
				.isInstanceOf(DomainException.class)
				.hasMessage("A moeda é obrigatória.");
	}

	@Test
	void shouldAddAmountsInSameCurrency() {
		Money total = Money.of(new BigDecimal("10.25")).plus(Money.of(new BigDecimal("0.755")));

		assertThat(total).isEqualTo(Money.of(new BigDecimal("11.005")));
	}

	@Test
	void shouldSubtractAmountsInSameCurrency() {
		Money rest = Money.of(new BigDecimal("10")).minus(Money.of(new BigDecimal("10")));

		assertThat(rest).isEqualTo(Money.zero(BRL));
	}

	@Test
	void shouldNotSubtractToNegativeAmount() {
		assertThatThrownBy(() -> Money.of(BigDecimal.ONE).minus(Money.of(BigDecimal.TEN)))
				.isInstanceOf(DomainException.class)
				.hasMessage("O valor subtraído não pode ser maior que o valor original.");
	}

	@Test
	void shouldNotOperateOnDifferentCurrencies() {
		Money real = Money.of(BigDecimal.ONE, BRL);
		Money dollar = Money.of(BigDecimal.ONE, USD);

		assertThatThrownBy(() -> real.plus(dollar))
				.isInstanceOf(DomainException.class)
				.hasMessage("Não é possível operar valores em moedas diferentes (BRL e USD).");
		assertThatThrownBy(() -> real.minus(dollar)).isInstanceOf(DomainException.class);
	}

	@Test
	void shouldRequireOtherAmountInOperations() {
		assertThatThrownBy(() -> Money.of(BigDecimal.ONE).plus(null))
				.isInstanceOf(DomainException.class)
				.hasMessage("O valor é obrigatório.");
	}

	@Test
	void shouldMultiplyByFractionalQuantityAndRound() {
		Money total = Money.of(new BigDecimal("12.345")).times(new BigDecimal("1.5"));

		assertThat(total).isEqualTo(Money.of(new BigDecimal("18.518")));
	}

	@Test
	void shouldNotMultiplyByNegativeFactor() {
		assertThatThrownBy(() -> Money.of(BigDecimal.ONE).times(new BigDecimal("-1")))
				.isInstanceOf(DomainException.class)
				.hasMessage("O fator de multiplicação não pode ser negativo.");
	}

	@Test
	void shouldRequireFactor() {
		assertThatThrownBy(() -> Money.of(BigDecimal.ONE).times(null))
				.isInstanceOf(DomainException.class)
				.hasMessage("O fator de multiplicação é obrigatório.");
	}

}
