package com.techchallenge.autorepair.core.domain.enums;

import com.techchallenge.autorepair.core.domain.valueobjects.Quantity;

/**
 * Unidade em que um item de estoque é controlado. Vale para todas as quantidades do
 * item e para o preço unitário (ex.: preço por litro).
 * <p>
 * Itens controlados por unidade ({@link #UNIT}) só aceitam quantidades inteiras: não
 * existe 1,5 filtro de óleo. As demais unidades aceitam frações (até 3 casas decimais).
 */
public enum UnitOfMeasure {

	UNIT(true),
	LITER(false),
	KILOGRAM(false),
	METER(false);

	public static final String WHOLE_QUANTITIES_ONLY_MESSAGE =
			"Itens controlados por unidade só aceitam quantidades inteiras.";

	private final boolean wholeQuantitiesOnly;

	UnitOfMeasure(boolean wholeQuantitiesOnly) {
		this.wholeQuantitiesOnly = wholeQuantitiesOnly;
	}

	/** Diz se a quantidade pode ser expressa nesta unidade. */
	public boolean accepts(Quantity quantity) {
		return !wholeQuantitiesOnly || quantity.isWhole();
	}

}
