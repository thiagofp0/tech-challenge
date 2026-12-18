package com.techchallenge.autorepair.core.domain.valueobjects;

import java.time.Year;

import com.techchallenge.autorepair.core.domain.exceptions.DomainException;

/**
 * Ano do modelo do veículo, entre {@value #MIN} e o ano seguinte ao atual: as montadoras
 * lançam o modelo do ano seguinte antes da virada (um carro vendido em 2026 pode ser
 * modelo 2027). Um ano válido hoje continua válido nos anos seguintes.
 */
public record ModelYear(int value) {

	public static final int MIN = 1900;

	public ModelYear {
		int max = Year.now().getValue() + 1;
		if (value < MIN || value > max) {
			throw new DomainException("Ano do modelo inválido: informe um ano entre " + MIN + " e " + max + ".");
		}
	}

	public static ModelYear of(Integer value) {
		if (value == null) {
			throw new DomainException("O ano do modelo é obrigatório.");
		}
		return new ModelYear(value);
	}

}
