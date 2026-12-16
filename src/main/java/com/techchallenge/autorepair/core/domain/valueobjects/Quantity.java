package com.techchallenge.autorepair.core.domain.valueobjects;

import java.math.BigDecimal;
import java.math.RoundingMode;

import com.techchallenge.autorepair.core.domain.exceptions.DomainException;

/**
 * Quantidade de um item de estoque, na unidade de medida do item: em mãos, reservada,
 * disponível ou a de uma entrada de estoque.
 * <p>
 * Nunca é negativa, tem no máximo {@value #SCALE} casas decimais (uma quantidade com
 * mais casas é recusada, não arredondada: arredondar mudaria o estoque sem ninguém
 * pedir) e no máximo {@value #MAX_INTEGER_DIGITS} dígitos inteiros, como a coluna
 * {@code NUMERIC(10,3)}. Duas quantidades são iguais quando têm o mesmo valor
 * (2 = 2,000).
 */
public record Quantity(BigDecimal value) {

	public static final int SCALE = 3;
	public static final int MAX_INTEGER_DIGITS = 7;
	private static final BigDecimal LIMIT = BigDecimal.TEN.pow(MAX_INTEGER_DIGITS);

	public Quantity {
		if (value == null) {
			throw new DomainException("A quantidade é obrigatória.");
		}
		if (value.signum() < 0) {
			throw new DomainException("A quantidade não pode ser negativa.");
		}
		if (value.stripTrailingZeros().scale() > SCALE) {
			throw new DomainException("A quantidade deve ter no máximo " + SCALE + " casas decimais.");
		}
		if (value.compareTo(LIMIT) >= 0) {
			throw new DomainException("A quantidade deve ser menor que " + LIMIT.toPlainString() + ".");
		}
		value = value.setScale(SCALE, RoundingMode.UNNECESSARY);
	}

	public static Quantity of(BigDecimal value) {
		return new Quantity(value);
	}

	public static Quantity of(long value) {
		return new Quantity(BigDecimal.valueOf(value));
	}

	public static Quantity zero() {
		return new Quantity(BigDecimal.ZERO);
	}

	public Quantity plus(Quantity other) {
		return new Quantity(value.add(requireNonNull(other).value));
	}

	public Quantity minus(Quantity other) {
		if (isLessThan(requireNonNull(other))) {
			throw new DomainException("A quantidade subtraída não pode ser maior que a quantidade original.");
		}
		return new Quantity(value.subtract(other.value));
	}

	public boolean isZero() {
		return value.signum() == 0;
	}

	public boolean isWhole() {
		return value.stripTrailingZeros().scale() <= 0;
	}

	public boolean isLessThan(Quantity other) {
		return value.compareTo(requireNonNull(other).value) < 0;
	}

	private static Quantity requireNonNull(Quantity other) {
		if (other == null) {
			throw new DomainException("A quantidade é obrigatória.");
		}
		return other;
	}

}
