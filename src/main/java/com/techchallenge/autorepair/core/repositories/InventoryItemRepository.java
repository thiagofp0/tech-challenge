package com.techchallenge.autorepair.core.repositories;

import java.util.Optional;
import java.util.UUID;

import com.techchallenge.autorepair.core.domain.base.query.pagination.Page;
import com.techchallenge.autorepair.core.domain.base.query.pagination.Pagination;
import com.techchallenge.autorepair.core.domain.entities.InventoryItem;
import com.techchallenge.autorepair.core.domain.enums.InventoryItemType;

/**
 * Port de persistência do agregado {@link InventoryItem}. A implementação fica em
 * {@code infrastructure/plugin/repositories}.
 */
public interface InventoryItemRepository {

	Optional<InventoryItem> findById(UUID id);

	/** Id do item com este nome, sem diferenciar maiúsculas, se houver. */
	Optional<UUID> findIdByName(String name);

	/** O item aparece em alguma OS (reservado, utilizado ou liberado). */
	boolean isUsedInAnyServiceOrder(UUID id);

	/**
	 * Grava o item: insere se ele ainda não tem versão, senão atualiza conferindo a versão
	 * lida (lock otimista). Devolve o item com a versão nova.
	 */
	InventoryItem save(InventoryItem item);

	/** Exclui o item, conferindo a versão lida (lock otimista). */
	void delete(InventoryItem item);

	/** Itens ordenados por nome, com filtros opcionais de tipo e de trecho do nome. */
	Page<InventoryItem> search(InventoryItemType type, String nameContains, Pagination pagination);

}
