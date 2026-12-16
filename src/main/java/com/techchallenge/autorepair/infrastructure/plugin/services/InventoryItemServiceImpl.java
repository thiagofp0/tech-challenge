package com.techchallenge.autorepair.infrastructure.plugin.services;

import java.util.Optional;
import java.util.UUID;

import com.techchallenge.autorepair.core.domain.base.query.pagination.Page;
import com.techchallenge.autorepair.core.domain.base.query.pagination.Pagination;
import com.techchallenge.autorepair.core.domain.entities.InventoryItem;
import com.techchallenge.autorepair.core.domain.enums.InventoryItemType;
import com.techchallenge.autorepair.core.repositories.InventoryItemRepository;
import com.techchallenge.autorepair.core.services.InventoryItemService;
import org.springframework.stereotype.Component;

/**
 * Operações técnicas das peças e insumos (ADR-0016). Por enquanto todas vão ao
 * {@link InventoryItemRepository}; quando o estoque tiver mais passos técnicos (ex.:
 * histórico de movimentações, issue #41), é aqui que a ordem deles é orquestrada.
 * Cada operação é um único comando SQL, atômico por si só.
 */
@Component
public class InventoryItemServiceImpl implements InventoryItemService {

	private final InventoryItemRepository inventoryItemRepository;

	public InventoryItemServiceImpl(InventoryItemRepository inventoryItemRepository) {
		this.inventoryItemRepository = inventoryItemRepository;
	}

	@Override
	public Optional<InventoryItem> findInventoryItem(UUID id) {
		return inventoryItemRepository.findById(id);
	}

	@Override
	public Optional<UUID> findInventoryItemIdByName(String name) {
		return inventoryItemRepository.findIdByName(name);
	}

	@Override
	public boolean isUsedInAnyServiceOrder(UUID id) {
		return inventoryItemRepository.isUsedInAnyServiceOrder(id);
	}

	@Override
	public InventoryItem save(InventoryItem item) {
		return inventoryItemRepository.save(item);
	}

	@Override
	public void delete(InventoryItem item) {
		inventoryItemRepository.delete(item);
	}

	@Override
	public Page<InventoryItem> search(InventoryItemType type, String nameContains, Pagination pagination) {
		return inventoryItemRepository.search(type, nameContains, pagination);
	}

}
