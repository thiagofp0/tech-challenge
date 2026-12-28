package com.techchallenge.autorepair.infrastructure.mappers;

import java.util.UUID;

import com.techchallenge.autorepair.core.domain.base.query.pagination.Pagination;
import com.techchallenge.autorepair.core.domain.commands.inventoryitem.AddStockCommand;
import com.techchallenge.autorepair.core.domain.commands.inventoryitem.ChangeInventoryItemDetailsCommand;
import com.techchallenge.autorepair.core.domain.commands.inventoryitem.DeleteInventoryItemCommand;
import com.techchallenge.autorepair.core.domain.commands.inventoryitem.RegisterInventoryItemCommand;
import com.techchallenge.autorepair.core.domain.commands.inventoryitem.SearchInventoryItemsCommand;
import com.techchallenge.autorepair.core.domain.commands.inventoryitem.ViewInventoryItemDetailsCommand;
import com.techchallenge.autorepair.core.domain.entities.InventoryItem;
import com.techchallenge.autorepair.core.domain.enums.InventoryItemType;
import com.techchallenge.autorepair.core.domain.valueobjects.Money;
import com.techchallenge.autorepair.core.domain.valueobjects.Quantity;
import com.techchallenge.autorepair.infrastructure.dto.api.requestmodel.AddStockRequestModel;
import com.techchallenge.autorepair.infrastructure.dto.api.requestmodel.InventoryItemDetailsRequestModel;
import com.techchallenge.autorepair.infrastructure.dto.api.responsemodel.InventoryItemResponseModel;
import com.techchallenge.autorepair.infrastructure.dto.api.responsemodel.MoneyResponseModel;
import com.techchallenge.autorepair.infrastructure.dto.database.InventoryItemDbModel;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;

/**
 * Conversões das peças e insumos: o corpo e os parâmetros das requisições viram os
 * comandos do core (ADR-0017), o {@link InventoryItem} vira o corpo da resposta, e a
 * linha de {@code inventory_item} vira o {@link InventoryItem}, que valida o estado ao
 * ser construído. O preço é sempre em reais por enquanto (ADR-0015).
 */
@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class InventoryItemMapper {

	public static RegisterInventoryItemCommand toRegisterCommand(InventoryItemDetailsRequestModel request) {
		return new RegisterInventoryItemCommand(request.name(), request.description(), request.type(),
				request.unitOfMeasure(), Money.of(request.unitPrice()));
	}

	public static ChangeInventoryItemDetailsCommand toChangeDetailsCommand(UUID id,
			InventoryItemDetailsRequestModel request) {
		return new ChangeInventoryItemDetailsCommand(id, request.name(), request.description(), request.type(),
				request.unitOfMeasure(), Money.of(request.unitPrice()));
	}

	public static AddStockCommand toAddStockCommand(UUID id, AddStockRequestModel request) {
		return new AddStockCommand(id, Quantity.of(request.quantity()));
	}

	public static ViewInventoryItemDetailsCommand toViewDetailsCommand(UUID id) {
		return new ViewInventoryItemDetailsCommand(id);
	}

	public static DeleteInventoryItemCommand toDeleteCommand(UUID id) {
		return new DeleteInventoryItemCommand(id);
	}

	public static SearchInventoryItemsCommand toSearchCommand(InventoryItemType type, String name, int page,
			int size) {
		return new SearchInventoryItemsCommand(type, name, new Pagination(page, size));
	}

	public static InventoryItemResponseModel toResponse(InventoryItem item) {
		return new InventoryItemResponseModel(item.getId(), item.getName(), item.getDescription(), item.getType(),
				item.getUnitOfMeasure(),
				new MoneyResponseModel(item.getUnitPrice().amount(), item.getUnitPrice().currency().getCurrencyCode()),
				item.getOnHandQuantity().value(), item.getReservedQuantity().value(),
				item.getAvailableQuantity().value());
	}

	public static InventoryItem toDomain(InventoryItemDbModel row) {
		return new InventoryItem(row.id(), row.name(), row.description(), row.type(), row.unitOfMeasure(),
				Money.of(row.unitPrice()), Quantity.of(row.onHandQuantity()), Quantity.of(row.reservedQuantity()),
				row.version());
	}

}
