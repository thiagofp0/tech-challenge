package com.techchallenge.autorepair.core.domain.commands.serviceorder;

import com.techchallenge.autorepair.core.domain.exceptions.DomainException;
import com.techchallenge.autorepair.core.domain.valueobjects.CustomerDocument;
import com.techchallenge.autorepair.core.domain.valueobjects.LicensePlate;

/**
 * Comando "Consulta pelo status da OS realizada na API" (fluxo 2.3 do Event Storming;
 * ADR-0007, ADR-0017, issue #37), dado pelo cliente, sem login.
 * <p>
 * O documento (CPF/CNPJ) e a placa são a credencial do cliente e chegam aqui já validados
 * pelos value objects, com as mesmas regras do cadastro. O veículo ser daquele cliente
 * depende dos dados gravados e fica na {@code ServiceOrderApplication}.
 */
public record CheckServiceOrderStatusCommand(CustomerDocument customerDocument, LicensePlate licensePlate) {

	public CheckServiceOrderStatusCommand {
		if (customerDocument == null) {
			throw new DomainException("O documento do cliente é obrigatório.");
		}
		if (licensePlate == null) {
			throw new DomainException("A placa do veículo é obrigatória.");
		}
	}

}
