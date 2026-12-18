package com.techchallenge.autorepair.core.domain.commands.customer;

import java.util.UUID;

/** Comando "Visualiza os dados do cliente" (ADR-0017). */
public record ViewCustomerDetailsCommand(UUID customerId) {

	public ViewCustomerDetailsCommand {
		CustomerCommandRules.requireId(customerId);
	}

}
