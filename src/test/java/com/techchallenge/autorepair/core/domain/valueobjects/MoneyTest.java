package com.techchallenge.autorepair.core.domain.valueobjects;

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
	void shouldNotAcceptNegativeAmountThatRoundsToZero() {
		assertThatThrownBy(() -> Money.of(new BigDecimal("-0.0004")))
				.isInstanceOf(DomainException.class)
				.hasMessage("O valor não pode ser negativo.");
	}

	@Test
	void shouldAcceptPositiveAmountThatRoundsToZero() {
		assertThat(Money.of(new BigDecimal("0.0004"))).isEqualTo(Money.zero(BRL));
	}

	@Test
	void shouldHaveSameHashCodeWhenEqual() {
		assertThat(Money.of(new BigDecimal("7.5")))
				.hasSameHashCodeAs(Money.of(new BigDecimal("7.500")));
	}

	@Test
	void shouldBeEqualWhenCurrencyCreatedSeparately() {
		assertThat(Money.of(BigDecimal.ONE, Currency.getInstance("USD")))
				.isEqualTo(Money.of(BigDecimal.ONE, USD));
	}

	@Test
	void shouldRequireCurrencyForZero() {
		assertThatThrownBy(() -> Money.zero(null))
				.isInstanceOf(DomainException.class)
				.hasMessage("A moeda é obrigatória.");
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
		assertThatThrownBy(() -> real.minus(dollar))
				.isInstanceOf(DomainException.class)
				.hasMessage("Não é possível operar valores em moedas diferentes (BRL e USD).");
	}

	@Test
	void shouldKeepCurrencyInOperations() {
		Money dollar = Money.of(BigDecimal.TEN, USD);

		assertThat(dollar.plus(Money.of(BigDecimal.ONE, USD)).currency()).isEqualTo(USD);
		assertThat(dollar.minus(Money.of(BigDecimal.ONE, USD)).currency()).isEqualTo(USD);
		assertThat(dollar.times(BigDecimal.TEN).currency()).isEqualTo(USD);
	}

	@Test
	void shouldNotChangeOperandsInOperations() {
		Money ten = Money.of(BigDecimal.TEN);
		Money one = Money.of(BigDecimal.ONE);

		ten.plus(one);
		ten.minus(one);
		ten.times(BigDecimal.TEN);

		assertThat(ten).isEqualTo(Money.of(new BigDecimal("10.000")));
		assertThat(one).isEqualTo(Money.of(new BigDecimal("1.000")));
	}

	@Test
	void shouldAddZeroWithoutChangingAmount() {
		Money amount = Money.of(new BigDecimal("3.333"));

		assertThat(amount.plus(Money.zero(BRL))).isEqualTo(amount);
	}

	@Test
	void shouldRequireOtherAmountInSubtraction() {
		assertThatThrownBy(() -> Money.of(BigDecimal.ONE).minus(null))
				.isInstanceOf(DomainException.class)
				.hasMessage("O valor é obrigatório.");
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
	void shouldRoundHalfEvenWhenMultiplying() {
		// 0,005 × 0,5 = 0,0025: empate, arredonda para o par (0,002)
		assertThat(Money.of(new BigDecimal("0.005")).times(new BigDecimal("0.5")).amount()).hasToString("0.002");
		// 0,007 × 0,5 = 0,0035: empate, arredonda para o par (0,004)
		assertThat(Money.of(new BigDecimal("0.007")).times(new BigDecimal("0.5")).amount()).hasToString("0.004");
	}

	@Test
	void shouldMultiplyByZero() {
		assertThat(Money.of(new BigDecimal("99.99")).times(BigDecimal.ZERO)).isEqualTo(Money.zero(BRL));
	}

	@Test
	void shouldKeepAmountWhenMultiplyingByOne() {
		Money amount = Money.of(new BigDecimal("99.99"));

		assertThat(amount.times(BigDecimal.ONE)).isEqualTo(amount);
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
