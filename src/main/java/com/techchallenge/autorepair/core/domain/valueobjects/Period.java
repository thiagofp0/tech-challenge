package com.techchallenge.autorepair.core.domain.valueobjects;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Optional;

import com.techchallenge.autorepair.core.domain.exceptions.DomainException;

/**
 * Período de uma consulta, em dias inteiros no fuso da oficina: a data inicial e a final
 * fazem parte dele. As duas são opcionais: sem uma delas (nula), o período fica aberto
 * daquele lado, e sem as duas ele abrange todas as datas.
 */
public record Period(LocalDate startDate, LocalDate endDate) {

	/** Fuso da oficina: diz em que dia, para ela, um momento aconteceu. */
	public static final ZoneId SHOP_ZONE = ZoneId.of("America/Sao_Paulo");

	public Period {
		if (startDate != null && endDate != null && startDate.isAfter(endDate)) {
			throw new DomainException("Período inválido: a data inicial não pode ser depois da data final.");
		}
	}

	/** Primeiro momento do período; vazio se ele não tem data inicial. */
	public Optional<Instant> startsAt() {
		return Optional.ofNullable(startDate).map(Period::startOfDay);
	}

	/**
	 * Primeiro momento depois do período, o começo do dia seguinte à data final, que já não
	 * faz parte dele; vazio se ele não tem data final.
	 */
	public Optional<Instant> endsBefore() {
		return Optional.ofNullable(endDate).map(date -> startOfDay(date.plusDays(1)));
	}

	private static Instant startOfDay(LocalDate date) {
		return date.atStartOfDay(SHOP_ZONE).toInstant();
	}

}
