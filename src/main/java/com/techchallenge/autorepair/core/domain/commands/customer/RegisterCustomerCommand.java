package com.techchallenge.autorepair.core.domain.commands.customer;

import com.techchallenge.autorepair.core.domain.entities.Customer;
import com.techchallenge.autorepair.core.domain.valueobjects.CustomerDocument;
import com.techchallenge.autorepair.core.domain.valueobjects.Email;
import com.techchallenge.autorepair.core.domain.valueobjects.PhoneNumber;

/**
 * Comando "Finaliza cadastro do cliente" (fluxo 1.1 do Event Storming; ADR-0017), depois
 * de "Inicia cadastro do cliente" e da política "Validar CPF/CNPJ do novo cliente": o
 * {@link CustomerDocument} chega aqui já validado (tamanho e dígitos verificadores).
 * <p>
 * Valida só o que está no pedido (ADR-0019): nome obrigatório com até
 * {@value Customer#NAME_MAX_LENGTH} caracteres, documento, e-mail e telefone informados.
 * A unicidade do documento depende dos clientes já cadastrados e fica na
 * {@code CustomerApplication}.
 */
public record RegisterCustomerCommand(String name, CustomerDocument document, Email email, PhoneNumber phone) {

	public RegisterCustomerCommand {
		name = CustomerCommandRules.requireName(name);
		CustomerCommandRules.requireContactDetails(document, email, phone);
	}

}
