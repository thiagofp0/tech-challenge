package com.techchallenge.autorepair.core.domain.commands.customer;

import java.util.UUID;

/**
 * Comando "Exclui o cadastro do cliente" (ADR-0017). Se a exclusão é permitida depende
 * do que está gravado (OS e veículos do cliente) e fica na {@code CustomerApplication}.
 */
public record DeleteCustomerCommand(UUID customerId) {

	public DeleteCustomerCommand {
		CustomerCommandRules.requireId(customerId);
	}

}
