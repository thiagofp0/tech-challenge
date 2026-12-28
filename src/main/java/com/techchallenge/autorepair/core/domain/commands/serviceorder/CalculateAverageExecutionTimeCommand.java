package com.techchallenge.autorepair.core.domain.commands.serviceorder;

import com.techchallenge.autorepair.core.domain.exceptions.DomainException;
import com.techchallenge.autorepair.core.domain.valueobjects.Period;

/**
 * Consulta do "Tempo Médio de Execução" (requisito do desafio, issue #46; ADR-0017) das OS
 * cuja execução terminou no período. O período é obrigatório, mas as datas dele são
 * opcionais: sem nenhuma, a média é de todas as OS executadas.
 */
public record CalculateAverageExecutionTimeCommand(Period period) {

	public CalculateAverageExecutionTimeCommand {
		if (period == null) {
			throw new DomainException("O período é obrigatório.");
		}
	}

}
