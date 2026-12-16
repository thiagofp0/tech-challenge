package com.techchallenge.autorepair.core.application;

import java.util.UUID;

import com.techchallenge.autorepair.core.domain.base.query.pagination.Page;
import com.techchallenge.autorepair.core.domain.commands.inventoryitem.AddStockCommand;
import com.techchallenge.autorepair.core.domain.commands.inventoryitem.ChangeInventoryItemDetailsCommand;
import com.techchallenge.autorepair.core.domain.commands.inventoryitem.DeleteInventoryItemCommand;
import com.techchallenge.autorepair.core.domain.commands.inventoryitem.RegisterInventoryItemCommand;
import com.techchallenge.autorepair.core.domain.commands.inventoryitem.SearchInventoryItemsCommand;
import com.techchallenge.autorepair.core.domain.commands.inventoryitem.ViewInventoryItemDetailsCommand;
import com.techchallenge.autorepair.core.domain.entities.InventoryItem;
import com.techchallenge.autorepair.core.domain.enums.UnitOfMeasure;
import com.techchallenge.autorepair.core.domain.exceptions.DomainException;
import com.techchallenge.autorepair.core.domain.exceptions.NotFoundException;
import com.techchallenge.autorepair.core.services.InventoryItemService;

/**
 * Casos de uso das peças e insumos (fluxo 3 do Event Storming, ADR-0009).
 * <p>
 * Recebe os comandos já válidos (ADR-0017) e confere as regras que dependem dos dados
 * gravados: o item existe, o nome é único, a unidade só muda sem saldo, a entrada de
 * estoque respeita a unidade do item e a exclusão só acontece sem reserva e sem OS. Como
 * a entidade não tem operações (ADR-0019), cada mudança cria uma nova instância com o
 * estado resultante, que o construtor do {@link InventoryItem} revalida. Buscar e
 * gravar fica com o {@link InventoryItemService}.
 */
public class InventoryItemApplication {

	static final String NOT_FOUND_MESSAGE = "Peça/insumo não encontrada.";

	private final InventoryItemService inventoryItemService;

	public InventoryItemApplication(InventoryItemService inventoryItemService) {
		this.inventoryItemService = inventoryItemService;
	}

	/** "Cadastrar nova peça/insumo": o item nasce sem estoque. */
	public InventoryItem registerInventoryItem(RegisterInventoryItemCommand command) {
		requireNameNotTaken(command.name(), null);
		InventoryItem item = InventoryItem.register(command.name(), command.description(), command.type(),
				command.unitOfMeasure(), command.unitPrice());
		return inventoryItemService.save(item);
	}

	/** "Visualiza os detalhes do item". */
	public InventoryItem viewInventoryItemDetails(ViewInventoryItemDetailsCommand command) {
		return findExisting(command.inventoryItemId());
	}

	/** "Identifica a peça/insumo no sistema", na "Listagem de peças cadastradas". */
	public Page<InventoryItem> searchInventoryItems(SearchInventoryItemsCommand command) {
		return inventoryItemService.search(command.type(), command.nameContains(), command.pagination());
	}

	/** "Adicionar mais exemplares do item no estoque": aumenta a quantidade em mãos. */
	public InventoryItem addStock(AddStockCommand command) {
		InventoryItem item = findExisting(command.inventoryItemId());
		if (!item.getUnitOfMeasure().accepts(command.quantity())) {
			throw new DomainException(UnitOfMeasure.WHOLE_QUANTITIES_ONLY_MESSAGE);
		}
		InventoryItem withStock = new InventoryItem(item.getId(), item.getName(), item.getDescription(),
				item.getType(), item.getUnitOfMeasure(), item.getUnitPrice(),
				item.getOnHandQuantity().plus(command.quantity()), item.getReservedQuantity(), item.getVersion());
		return inventoryItemService.save(withStock);
	}

	/**
	 * "Altera os detalhes da peça/insumo": nome, descrição, tipo, unidade e preço. As
	 * quantidades não mudam, e a unidade de medida só muda sem saldo (em mãos e
	 * reservada iguais a zero), senão o saldo perderia o sentido.
	 */
	public InventoryItem changeInventoryItemDetails(ChangeInventoryItemDetailsCommand command) {
		InventoryItem item = findExisting(command.inventoryItemId());
		if (command.unitOfMeasure() != item.getUnitOfMeasure() && item.hasStock()) {
			throw new DomainException(
					"A unidade de medida só pode ser alterada quando o item não tem quantidade em mãos nem reservada.");
		}
		requireNameNotTaken(command.name(), item.getId());
		InventoryItem changed = new InventoryItem(item.getId(), command.name(), command.description(),
				command.type(), command.unitOfMeasure(), command.unitPrice(), item.getOnHandQuantity(),
				item.getReservedQuantity(), item.getVersion());
		return inventoryItemService.save(changed);
	}

	/**
	 * "Exclui o cadastro do item". Proibido quando o item tem reserva ou aparece em
	 * alguma OS (ADR-0009).
	 */
	public void deleteInventoryItem(DeleteInventoryItemCommand command) {
		InventoryItem item = findExisting(command.inventoryItemId());
		if (item.hasReservations()) {
			throw new DomainException("A peça/insumo não pode ser excluída porque tem quantidade reservada para OS.");
		}
		if (inventoryItemService.isUsedInAnyServiceOrder(item.getId())) {
			throw new DomainException("A peça/insumo não pode ser excluída porque aparece em uma ou mais OS.");
		}
		inventoryItemService.delete(item);
	}

	private InventoryItem findExisting(UUID id) {
		return inventoryItemService.findInventoryItem(id).orElseThrow(() -> new NotFoundException(NOT_FOUND_MESSAGE));
	}

	/** O nome é único sem diferenciar maiúsculas; o próprio item pode manter o nome na edição. */
	private void requireNameNotTaken(String name, UUID currentItemId) {
		inventoryItemService.findInventoryItemIdByName(name)
			.filter(ownerId -> !ownerId.equals(currentItemId))
			.ifPresent(ownerId -> {
				throw new DomainException("Já existe uma peça/insumo com o nome \"" + name + "\".");
			});
	}

}
