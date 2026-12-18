package com.techchallenge.autorepair.core.domain.commands.customer;

import com.techchallenge.autorepair.core.domain.base.query.pagination.Pagination;
import com.techchallenge.autorepair.core.domain.entities.Customer;
import com.techchallenge.autorepair.core.domain.exceptions.DomainException;
import com.techchallenge.autorepair.core.domain.valueobjects.CustomerDocument;

/**
 * Comando "Pesquisa cadastro do cliente no sistema" sobre o modelo de leitura "Tela de
 * listagem de clientes" (fluxo 1.1 do Event Storming; ADR-0017).
 * <p>
 * Os filtros são opcionais e podem ser combinados: o documento (CPF/CNPJ), exato e já
 * validado, e um trecho do nome (sem diferenciar maiúsculas). Pelo documento, a página
 * traz o cliente ("Cliente identificado") ou vem vazia ("Cliente não identificado", que
 * leva ao cadastro). Um trecho em branco vira ausente. A página é obrigatória (ADR-0018).
 */
public record SearchCustomersCommand(String nameContains, CustomerDocument document, Pagination pagination) {

	public SearchCustomersCommand {
		nameContains = nameContains == null || nameContains.isBlank() ? null : nameContains.strip();
		if (nameContains != null && nameContains.length() > Customer.NAME_MAX_LENGTH) {
			throw new DomainException(
					"O trecho do nome pesquisado deve ter no máximo " + Customer.NAME_MAX_LENGTH + " caracteres.");
		}
		if (pagination == null) {
			throw new DomainException("A paginação é obrigatória.");
		}
	}

}
