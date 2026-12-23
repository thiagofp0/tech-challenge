package com.techchallenge.autorepair.core.domain.commands.serviceorder;

import java.util.LinkedHashSet;
import java.util.Set;
import java.util.UUID;

import com.techchallenge.autorepair.core.domain.base.query.pagination.Pagination;
import com.techchallenge.autorepair.core.domain.exceptions.DomainException;

/**
 * Consulta da "Listagem de OS", que inclui a "Tela de listagem de OS Recebidas" do
 * mecânico (fluxo 1.4 do Event Storming; ADR-0017, issue #36).
 * <p>
 * Todos os filtros são opcionais e podem ser combinados: um ou mais status, o cliente
 * atendido e o veículo. Um filtro não informado (nulo ou em branco) é desconsiderado;
 * sem nenhum filtro, a consulta traz todas as OS, paginadas. Os status vêm como texto (o
 * nome do status, ex.: {@code RECEIVED}), porque nenhum comando carrega o
 * {@code ServiceOrderStatus}, para nenhum deles poder definir o status da OS (ADR-0029);
 * a {@code ServiceOrderApplication} converte o texto e recusa um status desconhecido. A
 * página é obrigatória (ADR-0018).
 */
public record SearchServiceOrdersCommand(Set<String> statuses, UUID customerId, UUID vehicleId,
		Pagination pagination) {

	public SearchServiceOrdersCommand {
		statuses = informedStatuses(statuses);
		if (pagination == null) {
			throw new DomainException("A paginação é obrigatória.");
		}
	}

	/** Os status informados, sem espaços nas pontas; os nulos e em branco são desconsiderados. */
	private static Set<String> informedStatuses(Set<String> statuses) {
		if (statuses == null) {
			return Set.of();
		}
		Set<String> informed = new LinkedHashSet<>();
		for (String status : statuses) {
			if (status != null && !status.isBlank()) {
				informed.add(status.strip());
			}
		}
		return Set.copyOf(informed);
	}

}
