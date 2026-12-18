package com.techchallenge.autorepair.core.repositories;

import java.util.Optional;
import java.util.UUID;

import com.techchallenge.autorepair.core.domain.base.query.pagination.Page;
import com.techchallenge.autorepair.core.domain.base.query.pagination.Pagination;
import com.techchallenge.autorepair.core.domain.entities.Customer;
import com.techchallenge.autorepair.core.domain.valueobjects.CustomerDocument;

/**
 * Port de persistência do agregado {@link Customer}. A implementação fica em
 * {@code infrastructure/plugin/repositories}.
 */
public interface CustomerRepository {

	Optional<Customer> findById(UUID id);

	/** Id do cliente com este documento (tipo e número), se houver. */
	Optional<UUID> findIdByDocument(CustomerDocument document);

	/** O cliente aparece em alguma OS, em qualquer status. */
	boolean hasAnyServiceOrder(UUID id);

	/** O cliente tem algum veículo cadastrado. */
	boolean hasAnyVehicle(UUID id);

	/**
	 * Grava o cliente: insere se ele ainda não tem versão, senão atualiza conferindo a
	 * versão lida (lock otimista). Devolve o cliente com a versão nova.
	 */
	Customer save(Customer customer);

	/** Exclui o cliente, conferindo a versão lida (lock otimista). */
	void delete(Customer customer);

	/**
	 * Clientes ordenados por nome, com filtros opcionais de trecho do nome e de documento
	 * exato ({@code null} = sem filtro).
	 */
	Page<Customer> search(String nameContains, CustomerDocument document, Pagination pagination);

}
