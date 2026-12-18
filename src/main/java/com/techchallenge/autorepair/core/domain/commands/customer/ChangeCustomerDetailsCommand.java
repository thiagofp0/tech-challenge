package com.techchallenge.autorepair.core.domain.commands.customer;

import java.util.UUID;

import com.techchallenge.autorepair.core.domain.valueobjects.CustomerDocument;
import com.techchallenge.autorepair.core.domain.valueobjects.Email;
import com.techchallenge.autorepair.core.domain.valueobjects.PhoneNumber;

/**
 * Comando "Altera os dados do cliente" (ADR-0017): o cliente e os novos nome, documento,
 * e-mail e telefone. O documento pode mudar, por exemplo para corrigir um erro de
 * digitação no cadastro.
 * <p>
 * Valida só o que está no pedido (ADR-0019), com as mesmas regras do cadastro. As regras
 * que dependem do cliente gravado (ele existe, o documento continua único) ficam na
 * {@code CustomerApplication}.
 */
public record ChangeCustomerDetailsCommand(UUID customerId, String name, CustomerDocument document, Email email,
		PhoneNumber phone) {

	public ChangeCustomerDetailsCommand {
		CustomerCommandRules.requireId(customerId);
		name = CustomerCommandRules.requireName(name);
		CustomerCommandRules.requireContactDetails(document, email, phone);
	}

}
