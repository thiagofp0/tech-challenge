package com.techchallenge.autorepair.core.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.techchallenge.autorepair.core.domain.base.query.pagination.Page;
import com.techchallenge.autorepair.core.domain.base.query.pagination.Pagination;
import com.techchallenge.autorepair.core.domain.commands.inventoryitem.AddStockCommand;
import com.techchallenge.autorepair.core.domain.commands.inventoryitem.ChangeInventoryItemDetailsCommand;
import com.techchallenge.autorepair.core.domain.commands.inventoryitem.DeleteInventoryItemCommand;
import com.techchallenge.autorepair.core.domain.commands.inventoryitem.RegisterInventoryItemCommand;
import com.techchallenge.autorepair.core.domain.commands.inventoryitem.SearchInventoryItemsCommand;
import com.techchallenge.autorepair.core.domain.commands.inventoryitem.ViewInventoryItemDetailsCommand;
import com.techchallenge.autorepair.core.domain.entities.InventoryItem;
import com.techchallenge.autorepair.core.domain.enums.InventoryItemType;
import com.techchallenge.autorepair.core.domain.enums.UnitOfMeasure;
import com.techchallenge.autorepair.core.domain.exceptions.DomainException;
import com.techchallenge.autorepair.core.domain.exceptions.NotFoundException;
import com.techchallenge.autorepair.core.domain.valueobjects.Money;
import com.techchallenge.autorepair.core.domain.valueobjects.Quantity;
import com.techchallenge.autorepair.core.services.InventoryItemService;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class InventoryItemApplicationTest {

	private static final UUID ID = UUID.randomUUID();
	private static final Money PRICE = Money.of(new BigDecimal("39.90"));
	private static final Money NEW_PRICE = Money.of(new BigDecimal("45"));

	@Mock
	private InventoryItemService inventoryItemService;

	@InjectMocks
	private InventoryItemApplication application;

	@Nested
	class RegisterInventoryItem {

		@Test
		void shouldRegisterTheItemWithoutStock() {
			when(inventoryItemService.findInventoryItemIdByName("Filtro de óleo")).thenReturn(Optional.empty());
			when(inventoryItemService.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

			InventoryItem item = application.registerInventoryItem(new RegisterInventoryItemCommand("Filtro de óleo",
					"Motores 1.0", InventoryItemType.PART, UnitOfMeasure.UNIT, PRICE));

			assertThat(item.getName()).isEqualTo("Filtro de óleo");
			assertThat(item.getDescription()).isEqualTo("Motores 1.0");
			assertThat(item.getUnitPrice()).isEqualTo(PRICE);
			assertThat(item.getOnHandQuantity()).isEqualTo(Quantity.zero());
			assertThat(item.getReservedQuantity()).isEqualTo(Quantity.zero());
			assertThat(item.getVersion()).isNull();
		}

		@Test
		void shouldNotRegisterWhenTheNameIsTaken() {
			when(inventoryItemService.findInventoryItemIdByName("Filtro de óleo"))
				.thenReturn(Optional.of(UUID.randomUUID()));

			assertThatThrownBy(() -> application.registerInventoryItem(new RegisterInventoryItemCommand(
					"Filtro de óleo", null, InventoryItemType.PART, UnitOfMeasure.UNIT, PRICE)))
				.isInstanceOf(DomainException.class)
				.hasMessage("Já existe uma peça/insumo com o nome \"Filtro de óleo\".");
			verify(inventoryItemService, never()).save(any());
		}

	}

	@Nested
	class ViewAndSearch {

		@Test
		void shouldViewTheDetailsOfAnExistingItem() {
			InventoryItem item = storedItem(UnitOfMeasure.UNIT, "5", "0");
			when(inventoryItemService.findInventoryItem(ID)).thenReturn(Optional.of(item));

			assertThat(application.viewInventoryItemDetails(new ViewInventoryItemDetailsCommand(ID))).isSameAs(item);
		}

		@Test
		void shouldNotViewAnUnknownItem() {
			when(inventoryItemService.findInventoryItem(ID)).thenReturn(Optional.empty());

			assertThatThrownBy(() -> application.viewInventoryItemDetails(new ViewInventoryItemDetailsCommand(ID)))
				.isInstanceOf(NotFoundException.class)
				.hasMessage("Peça/insumo não encontrada.");
		}

		@Test
		void shouldSearchWithTheFiltersOfTheCommand() {
			Pagination pagination = new Pagination(1, 10);
			Page<InventoryItem> page = new Page<>(List.of(storedItem(UnitOfMeasure.UNIT, "1", "0")), pagination, 11);
			when(inventoryItemService.search(InventoryItemType.PART, "filtro", pagination)).thenReturn(page);

			assertThat(application.searchInventoryItems(
					new SearchInventoryItemsCommand(InventoryItemType.PART, " filtro ", pagination)))
				.isSameAs(page);
		}

	}

	@Nested
	class AddStock {

		@Test
		void shouldAddToTheOnHandQuantityKeepingTheRest() {
			InventoryItem item = storedItem(UnitOfMeasure.UNIT, "5", "2");
			when(inventoryItemService.findInventoryItem(ID)).thenReturn(Optional.of(item));
			when(inventoryItemService.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

			InventoryItem result = application.addStock(new AddStockCommand(ID, Quantity.of(10)));

			assertThat(result.getOnHandQuantity()).isEqualTo(Quantity.of(15));
			assertThat(result.getReservedQuantity()).isEqualTo(Quantity.of(2));
			assertThat(result.getAvailableQuantity()).isEqualTo(Quantity.of(13));
			assertThat(result.getVersion()).isEqualTo(item.getVersion());
			assertThat(result.getName()).isEqualTo(item.getName());
			assertThat(item.getOnHandQuantity()).as("a instância lida não muda").isEqualTo(Quantity.of(5));
		}

		@Test
		void shouldAddFractionalStockWhenNotControlledByUnit() {
			when(inventoryItemService.findInventoryItem(ID))
				.thenReturn(Optional.of(storedItem(UnitOfMeasure.LITER, "1.5", "0")));
			when(inventoryItemService.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

			assertThat(application.addStock(new AddStockCommand(ID, Quantity.of(new BigDecimal("0.75"))))
				.getOnHandQuantity()).isEqualTo(Quantity.of(new BigDecimal("2.25")));
		}

		@Test
		void shouldNotAddFractionalStockWhenControlledByUnit() {
			when(inventoryItemService.findInventoryItem(ID))
				.thenReturn(Optional.of(storedItem(UnitOfMeasure.UNIT, "5", "0")));

			assertThatThrownBy(() -> application.addStock(new AddStockCommand(ID, Quantity.of(new BigDecimal("1.5")))))
				.isInstanceOf(DomainException.class)
				.hasMessage("Itens controlados por unidade só aceitam quantidades inteiras.");
			verify(inventoryItemService, never()).save(any());
		}

		@Test
		void shouldNotAddStockBeyondTheQuantityLimit() {
			when(inventoryItemService.findInventoryItem(ID))
				.thenReturn(Optional.of(storedItem(UnitOfMeasure.UNIT, "9999999", "0")));

			assertThatThrownBy(() -> application.addStock(new AddStockCommand(ID, Quantity.of(1))))
				.isInstanceOf(DomainException.class)
				.hasMessage("A quantidade deve ser menor que 10000000.");
			verify(inventoryItemService, never()).save(any());
		}

		@Test
		void shouldNotAddStockToAnUnknownItem() {
			when(inventoryItemService.findInventoryItem(ID)).thenReturn(Optional.empty());

			assertThatThrownBy(() -> application.addStock(new AddStockCommand(ID, Quantity.of(1))))
				.isInstanceOf(NotFoundException.class)
				.hasMessage("Peça/insumo não encontrada.");
		}

	}

	@Nested
	class ChangeInventoryItemDetails {

		@Test
		void shouldChangeTheDetailsKeepingTheQuantitiesAndVersion() {
			InventoryItem item = storedItem(UnitOfMeasure.LITER, "10", "4");
			when(inventoryItemService.findInventoryItem(ID)).thenReturn(Optional.of(item));
			when(inventoryItemService.findInventoryItemIdByName("Óleo sintético")).thenReturn(Optional.empty());
			when(inventoryItemService.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

			InventoryItem result = application.changeInventoryItemDetails(new ChangeInventoryItemDetailsCommand(ID,
					"Óleo sintético", "Nova descrição", InventoryItemType.PART, UnitOfMeasure.LITER, NEW_PRICE));

			assertThat(result.getId()).isEqualTo(ID);
			assertThat(result.getName()).isEqualTo("Óleo sintético");
			assertThat(result.getDescription()).isEqualTo("Nova descrição");
			assertThat(result.getType()).isEqualTo(InventoryItemType.PART);
			assertThat(result.getUnitPrice()).isEqualTo(NEW_PRICE);
			assertThat(result.getOnHandQuantity()).isEqualTo(Quantity.of(10));
			assertThat(result.getReservedQuantity()).isEqualTo(Quantity.of(4));
			assertThat(result.getVersion()).isEqualTo(item.getVersion());
		}

		@Test
		void shouldKeepItsOwnName() {
			when(inventoryItemService.findInventoryItem(ID))
				.thenReturn(Optional.of(storedItem(UnitOfMeasure.LITER, "10", "0")));
			when(inventoryItemService.findInventoryItemIdByName("Óleo 5W30")).thenReturn(Optional.of(ID));
			when(inventoryItemService.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

			assertThat(application.changeInventoryItemDetails(changeCommand("Óleo 5W30", UnitOfMeasure.LITER))
				.getUnitPrice()).isEqualTo(NEW_PRICE);
		}

		@Test
		void shouldNotTakeTheNameOfAnotherItem() {
			when(inventoryItemService.findInventoryItem(ID))
				.thenReturn(Optional.of(storedItem(UnitOfMeasure.LITER, "10", "0")));
			when(inventoryItemService.findInventoryItemIdByName("Filtro de ar"))
				.thenReturn(Optional.of(UUID.randomUUID()));

			assertThatThrownBy(
					() -> application.changeInventoryItemDetails(changeCommand("Filtro de ar", UnitOfMeasure.LITER)))
				.isInstanceOf(DomainException.class)
				.hasMessage("Já existe uma peça/insumo com o nome \"Filtro de ar\".");
			verify(inventoryItemService, never()).save(any());
		}

		@Test
		void shouldChangeTheUnitOfMeasureWhenThereIsNoStock() {
			when(inventoryItemService.findInventoryItem(ID))
				.thenReturn(Optional.of(storedItem(UnitOfMeasure.LITER, "0", "0")));
			when(inventoryItemService.findInventoryItemIdByName("Óleo 5W30")).thenReturn(Optional.of(ID));
			when(inventoryItemService.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

			assertThat(application.changeInventoryItemDetails(changeCommand("Óleo 5W30", UnitOfMeasure.KILOGRAM))
				.getUnitOfMeasure()).isEqualTo(UnitOfMeasure.KILOGRAM);
		}

		@Test
		void shouldNotChangeTheUnitOfMeasureWhenThereIsStockOnHand() {
			when(inventoryItemService.findInventoryItem(ID))
				.thenReturn(Optional.of(storedItem(UnitOfMeasure.LITER, "10", "0")));

			assertThatThrownBy(
					() -> application.changeInventoryItemDetails(changeCommand("Óleo 5W30", UnitOfMeasure.KILOGRAM)))
				.isInstanceOf(DomainException.class)
				.hasMessage(
						"A unidade de medida só pode ser alterada quando o item não tem quantidade em mãos nem reservada.");
			verify(inventoryItemService, never()).save(any());
		}

		@Test
		void shouldNotChangeAnUnknownItem() {
			when(inventoryItemService.findInventoryItem(ID)).thenReturn(Optional.empty());

			assertThatThrownBy(
					() -> application.changeInventoryItemDetails(changeCommand("Óleo 5W30", UnitOfMeasure.LITER)))
				.isInstanceOf(NotFoundException.class);
		}

		private ChangeInventoryItemDetailsCommand changeCommand(String name, UnitOfMeasure unit) {
			return new ChangeInventoryItemDetailsCommand(ID, name, null, InventoryItemType.SUPPLY, unit, NEW_PRICE);
		}

	}

	@Nested
	class DeleteInventoryItem {

		@Test
		void shouldDeleteAnItemWithoutReservationsThatIsInNoServiceOrder() {
			InventoryItem item = storedItem(UnitOfMeasure.UNIT, "3", "0");
			when(inventoryItemService.findInventoryItem(ID)).thenReturn(Optional.of(item));
			when(inventoryItemService.isUsedInAnyServiceOrder(ID)).thenReturn(false);

			application.deleteInventoryItem(new DeleteInventoryItemCommand(ID));

			ArgumentCaptor<InventoryItem> deleted = ArgumentCaptor.forClass(InventoryItem.class);
			verify(inventoryItemService).delete(deleted.capture());
			assertThat(deleted.getValue()).isSameAs(item);
		}

		@Test
		void shouldNotDeleteAnItemWithReservations() {
			when(inventoryItemService.findInventoryItem(ID))
				.thenReturn(Optional.of(storedItem(UnitOfMeasure.UNIT, "3", "1")));

			assertThatThrownBy(() -> application.deleteInventoryItem(new DeleteInventoryItemCommand(ID)))
				.isInstanceOf(DomainException.class)
				.hasMessage("A peça/insumo não pode ser excluída porque tem quantidade reservada para OS.");
			verify(inventoryItemService, never()).delete(any());
		}

		@Test
		void shouldNotDeleteAnItemThatIsInAServiceOrder() {
			when(inventoryItemService.findInventoryItem(ID))
				.thenReturn(Optional.of(storedItem(UnitOfMeasure.UNIT, "3", "0")));
			when(inventoryItemService.isUsedInAnyServiceOrder(ID)).thenReturn(true);

			assertThatThrownBy(() -> application.deleteInventoryItem(new DeleteInventoryItemCommand(ID)))
				.isInstanceOf(DomainException.class)
				.hasMessage("A peça/insumo não pode ser excluída porque aparece em uma ou mais OS.");
			verify(inventoryItemService, never()).delete(any());
		}

		@Test
		void shouldNotDeleteAnUnknownItem() {
			when(inventoryItemService.findInventoryItem(ID)).thenReturn(Optional.empty());

			assertThatThrownBy(() -> application.deleteInventoryItem(new DeleteInventoryItemCommand(ID)))
				.isInstanceOf(NotFoundException.class)
				.hasMessage("Peça/insumo não encontrada.");
		}

	}

	private static InventoryItem storedItem(UnitOfMeasure unit, String onHand, String reserved) {
		return new InventoryItem(ID, "Óleo 5W30", "Sintético", InventoryItemType.SUPPLY, unit, PRICE,
				Quantity.of(new BigDecimal(onHand)), Quantity.of(new BigDecimal(reserved)), 7L);
	}

}
