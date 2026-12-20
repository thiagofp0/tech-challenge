package com.techchallenge.autorepair.infrastructure.mappers;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import com.techchallenge.autorepair.core.domain.base.query.pagination.Page;
import com.techchallenge.autorepair.core.domain.base.query.pagination.Pagination;
import com.techchallenge.autorepair.core.domain.commands.inventoryitem.ChangeInventoryItemDetailsCommand;
import com.techchallenge.autorepair.core.domain.commands.inventoryitem.RegisterInventoryItemCommand;
import com.techchallenge.autorepair.core.domain.commands.inventoryitem.SearchInventoryItemsCommand;
import com.techchallenge.autorepair.core.domain.entities.InventoryItem;
import com.techchallenge.autorepair.core.domain.enums.InventoryItemType;
import com.techchallenge.autorepair.core.domain.enums.UnitOfMeasure;
import com.techchallenge.autorepair.core.domain.exceptions.DomainException;
import com.techchallenge.autorepair.core.domain.valueobjects.Money;
import com.techchallenge.autorepair.core.domain.valueobjects.Quantity;
import com.techchallenge.autorepair.infrastructure.dto.api.requestmodel.AddStockRequestModel;
import com.techchallenge.autorepair.infrastructure.dto.api.requestmodel.InventoryItemDetailsRequestModel;
import com.techchallenge.autorepair.infrastructure.dto.api.responsemodel.InventoryItemResponseModel;
import com.techchallenge.autorepair.infrastructure.dto.api.responsemodel.PageResponseModel;
import com.techchallenge.autorepair.infrastructure.dto.database.InventoryItemDbModel;
import org.junit.jupiter.api.Test;

class InventoryItemMapperTest {

	private static final UUID ID = UUID.randomUUID();
	private static final InventoryItemDetailsRequestModel DETAILS = new InventoryItemDetailsRequestModel(" Óleo 5W30 ",
			"Sintético", InventoryItemType.SUPPLY, UnitOfMeasure.LITER, new BigDecimal("42.5"));

	@Test
	void shouldMapTheDetailsToTheRegisterAndChangeCommands() {
		RegisterInventoryItemCommand register = InventoryItemMapper.toRegisterCommand(DETAILS);
		ChangeInventoryItemDetailsCommand change = InventoryItemMapper.toChangeDetailsCommand(ID, DETAILS);

		assertThat(register.name()).isEqualTo("Óleo 5W30");
		assertThat(register.unitPrice()).isEqualTo(Money.of(new BigDecimal("42.5")));
		assertThat(change.inventoryItemId()).isEqualTo(ID);
		assertThat(change.unitOfMeasure()).isEqualTo(UnitOfMeasure.LITER);
		assertThat(change.description()).isEqualTo("Sintético");
	}

	@Test
	void shouldMapTheOtherCommands() {
		assertThat(InventoryItemMapper.toAddStockCommand(ID, new AddStockRequestModel(new BigDecimal("1.5"))).quantity())
			.isEqualTo(Quantity.of(new BigDecimal("1.5")));
		assertThat(InventoryItemMapper.toViewDetailsCommand(ID).inventoryItemId()).isEqualTo(ID);
		assertThat(InventoryItemMapper.toDeleteCommand(ID).inventoryItemId()).isEqualTo(ID);
		SearchInventoryItemsCommand search = InventoryItemMapper.toSearchCommand(InventoryItemType.PART, "filtro", 2,
				10);
		assertThat(search.pagination()).isEqualTo(new Pagination(2, 10));
		assertThat(search.nameContains()).isEqualTo("filtro");
	}

	@Test
	void shouldLetTheCommandRejectInvalidValues() {
		assertThatThrownBy(() -> InventoryItemMapper.toAddStockCommand(ID, new AddStockRequestModel(BigDecimal.ZERO)))
			.isInstanceOf(DomainException.class);
	}

	@Test
	void shouldMapTheItemToTheResponseWithTheAvailableQuantity() {
		InventoryItem item = new InventoryItem(ID, "Óleo 5W30", null, InventoryItemType.SUPPLY, UnitOfMeasure.LITER,
				Money.of(new BigDecimal("42.5")), Quantity.of(10), Quantity.of(new BigDecimal("2.5")), 4L);

		InventoryItemResponseModel response = InventoryItemMapper.toResponse(item);

		assertThat(response.id()).isEqualTo(ID);
		assertThat(response.unitPrice().amount()).isEqualByComparingTo("42.5");
		assertThat(response.unitPrice().currency()).isEqualTo("BRL");
		assertThat(response.onHandQuantity()).isEqualByComparingTo("10");
		assertThat(response.reservedQuantity()).isEqualByComparingTo("2.5");
		assertThat(response.availableQuantity()).isEqualByComparingTo("7.5");
	}

	@Test
	void shouldMapTheRowToTheDomain() {
		InventoryItem item = InventoryItemMapper.toDomain(new InventoryItemDbModel(ID, "Filtro", null,
				InventoryItemType.PART, UnitOfMeasure.UNIT, new BigDecimal("10.000"), new BigDecimal("3.000"),
				BigDecimal.ZERO, 2));

		assertThat(item.getUnitPrice()).isEqualTo(Money.of(BigDecimal.TEN));
		assertThat(item.getOnHandQuantity()).isEqualTo(Quantity.of(3));
		assertThat(item.getVersion()).isEqualTo(2L);
	}

	@Test
	void shouldMapAPage() {
		Page<String> page = new Page<>(List.of("a", "bb"), new Pagination(1, 2), 5);

		PageResponseModel<Integer> response = PageMapper.toResponse(page, String::length);

		assertThat(response.items()).containsExactly(1, 2);
		assertThat(response.page()).isEqualTo(1);
		assertThat(response.size()).isEqualTo(2);
		assertThat(response.totalItems()).isEqualTo(5);
		assertThat(response.totalPages()).isEqualTo(3);
	}

}
