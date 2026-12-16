package com.techchallenge.autorepair.core.services;

import java.util.Optional;
import java.util.UUID;

import com.techchallenge.autorepair.core.domain.base.query.pagination.Page;
import com.techchallenge.autorepair.core.domain.base.query.pagination.Pagination;
import com.techchallenge.autorepair.core.domain.entities.InventoryItem;
import com.techchallenge.autorepair.core.domain.enums.InventoryItemType;

/**
 * Ponte entre o core e a infraestrutura para as peças e insumos (ADR-0016). A
 * {@code InventoryItemApplication} decide as regras e chama este serviço para buscar
 * os dados de que elas precisam e para gravar o resultado, sem saber como isso é
 * feito: isso fica no {@code InventoryItemServiceImpl}, em {@code infrastructure}.
 */
public interface InventoryItemService {

	Optional<InventoryItem> findInventoryItem(UUID id);

	/** Id do item com este nome, sem diferenciar maiúsculas, se houver. */
	Optional<UUID> findInventoryItemIdByName(String name);

	/** O item aparece em alguma OS (reservado, utilizado ou liberado). */
	boolean isUsedInAnyServiceOrder(UUID id);

	/** Grava o item novo ou alterado e devolve o item com a versão nova. */
	InventoryItem save(InventoryItem item);

	void delete(InventoryItem item);

	Page<InventoryItem> search(InventoryItemType type, String nameContains, Pagination pagination);

}
