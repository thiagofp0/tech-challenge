package com.techchallenge.autorepair.core.domain.commands.vehicle;

import java.util.UUID;

import com.techchallenge.autorepair.core.domain.base.query.pagination.Pagination;
import com.techchallenge.autorepair.core.domain.exceptions.DomainException;
import com.techchallenge.autorepair.core.domain.valueobjects.LicensePlate;

/**
 * Comando "Pesquisa placa do veículo na lista de veículos do cliente" sobre o modelo de
 * leitura "Tela de veículos do cliente" (fluxo 1.2 do Event Storming; ADR-0017).
 * <p>
 * Os filtros são opcionais e podem ser combinados: o cliente dono e a placa exata, já
 * validada. Com os dois, a página traz o veículo ("Veículo identificado") ou vem vazia
 * ("Veículo não identificado", que leva ao cadastro). A página é obrigatória (ADR-0018).
 */
public record SearchVehiclesCommand(UUID customerId, LicensePlate licensePlate, Pagination pagination) {

	public SearchVehiclesCommand {
		if (pagination == null) {
			throw new DomainException("A paginação é obrigatória.");
		}
	}

}
