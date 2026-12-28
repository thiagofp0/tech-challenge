package com.techchallenge.autorepair.infrastructure.mappers;

import java.text.NumberFormat;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

import com.techchallenge.autorepair.core.domain.valueobjects.Money;
import com.techchallenge.autorepair.core.domain.valueobjects.Quantity;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;

/**
 * Formatos brasileiros dos textos que o cliente lê (o e-mail e a página de decisão do
 * orçamento), para os dois mostrarem os mesmos valores do mesmo jeito. A API JSON não usa
 * estes formatos: ela devolve os valores crus.
 */
@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class BrazilianFormat {

	private static final Locale PT_BR = Locale.of("pt", "BR");

	/** Fuso da oficina, usado para mostrar datas ao cliente. */
	private static final ZoneId SHOP_ZONE = ZoneId.of("America/Sao_Paulo");

	private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("dd/MM/yyyy 'às' HH:mm", PT_BR)
		.withZone(SHOP_ZONE);

	/** Valor em reais no formato brasileiro, como "R$ 1.234,50" (até 3 casas, ADR-0015). */
	public static String money(Money money) {
		NumberFormat format = NumberFormat.getCurrencyInstance(PT_BR);
		format.setCurrency(money.currency());
		format.setMinimumFractionDigits(2);
		format.setMaximumFractionDigits(3);
		return format.format(money.amount());
	}

	/** Quantidade no formato brasileiro, sem zeros à direita, como "4,5". */
	public static String quantity(Quantity quantity) {
		NumberFormat format = NumberFormat.getNumberInstance(PT_BR);
		format.setMaximumFractionDigits(3);
		return format.format(quantity.value());
	}

	/** Data e hora no fuso da oficina, como "20/12/2026 às 14:30". */
	public static String dateTime(Instant instant) {
		return DATE_TIME.format(instant);
	}

}
