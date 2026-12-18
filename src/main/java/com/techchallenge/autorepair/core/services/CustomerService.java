package com.techchallenge.autorepair.core.services;

import java.util.Optional;
import java.util.UUID;

import com.techchallenge.autorepair.core.domain.base.query.pagination.Page;
import com.techchallenge.autorepair.core.domain.base.query.pagination.Pagination;
import com.techchallenge.autorepair.core.domain.entities.Customer;
import com.techchallenge.autorepair.core.domain.valueobjects.CustomerDocument;

/**
 * Ponte entre o core e a infraestrutura para o cliente (ADR-0016). A
 * {@code CustomerApplication} decide as regras e chama este serviço para buscar os dados
 * de que elas precisam e para gravar o resultado, sem saber como isso é feito: isso fica
 * no {@code CustomerServiceImpl}, em {@code infrastructure}.
 */
public interface CustomerService {

	Optional<Customer> findCustomer(UUID id);

	/** Id do cliente com este documento (tipo e número), se houver. */
	Optional<UUID> findCustomerIdByDocument(CustomerDocument document);

	/** O cliente aparece em alguma OS, em qualquer status. */
	boolean hasAnyServiceOrder(UUID id);

	/** O cliente tem algum veículo cadastrado. */
	boolean hasAnyVehicle(UUID id);

	/** Grava o cliente novo ou alterado e devolve o cliente com a versão nova. */
	Customer save(Customer customer);

	void delete(Customer customer);

	/**
	 * Clientes ordenados por nome, com filtros opcionais de trecho do nome e de documento
	 * exato ({@code null} = sem filtro).
	 */
	Page<Customer> search(String nameContains, CustomerDocument document, Pagination pagination);

}
