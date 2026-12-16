package com.techchallenge.autorepair.core.domain.valueobjects;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Currency;

import com.techchallenge.autorepair.core.domain.exceptions.DomainException;

/**
 * Valor monetário não negativo numa moeda (ADR-0015).
 * <p>
 * O valor é guardado com {@value #SCALE} casas decimais e arredondamento
 * {@link RoundingMode#HALF_EVEN}. A moeda padrão é o real (BRL); operações entre
 * moedas diferentes são recusadas.
 */
public record Money(BigDecimal amount, Currency currency) {

	public static final int SCALE = 3;
	public static final RoundingMode ROUNDING = RoundingMode.HALF_EVEN;
	public static final Currency DEFAULT_CURRENCY = Currency.getInstance("BRL");

	public Money {
		if (amount == null) {
			throw new DomainException("O valor é obrigatório.");
		}
		if (currency == null) {
			throw new DomainException("A moeda é obrigatória.");
		}
		// O sinal é conferido antes de arredondar: -0,0004 é negativo, mesmo virando 0,000
		if (amount.signum() < 0) {
			throw new DomainException("O valor não pode ser negativo.");
		}
		amount = amount.setScale(SCALE, ROUNDING);
	}

	public static Money of(BigDecimal amount) {
		return new Money(amount, DEFAULT_CURRENCY);
	}

	public static Money of(BigDecimal amount, Currency currency) {
		return new Money(amount, currency);
	}

	public static Money zero(Currency currency) {
		return new Money(BigDecimal.ZERO, currency);
	}

	public Money plus(Money other) {
		requireSameCurrency(other);
		return new Money(amount.add(other.amount), currency);
	}

	public Money minus(Money other) {
		requireSameCurrency(other);
		if (amount.compareTo(other.amount) < 0) {
			throw new DomainException("O valor subtraído não pode ser maior que o valor original.");
		}
		return new Money(amount.subtract(other.amount), currency);
	}

	public Money times(BigDecimal factor) {
		if (factor == null) {
			throw new DomainException("O fator de multiplicação é obrigatório.");
		}
		if (factor.signum() < 0) {
			throw new DomainException("O fator de multiplicação não pode ser negativo.");
		}
		return new Money(amount.multiply(factor), currency);
	}

	private void requireSameCurrency(Money other) {
		if (other == null) {
			throw new DomainException("O valor é obrigatório.");
		}
		if (!currency.equals(other.currency)) {
			throw new DomainException("Não é possível operar valores em moedas diferentes (%s e %s)."
					.formatted(currency.getCurrencyCode(), other.currency.getCurrencyCode()));
		}
	}

}
