package com.techchallenge.autorepair.infrastructure.plugin.services;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.techchallenge.autorepair.core.domain.base.query.pagination.Page;
import com.techchallenge.autorepair.core.domain.base.query.pagination.Pagination;
import com.techchallenge.autorepair.core.domain.entities.InventoryItem;
import com.techchallenge.autorepair.core.domain.enums.InventoryItemType;
import com.techchallenge.autorepair.core.domain.enums.UnitOfMeasure;
import com.techchallenge.autorepair.core.domain.valueobjects.Money;
import com.techchallenge.autorepair.core.repositories.InventoryItemRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/** As operações técnicas das peças e insumos vão ao repositório do agregado. */
@ExtendWith(MockitoExtension.class)
class InventoryItemServiceImplTest {

	private static final InventoryItem ITEM = InventoryItem.register("Filtro de óleo", null, InventoryItemType.PART,
			UnitOfMeasure.UNIT, Money.of(BigDecimal.TEN));

	@Mock
	private InventoryItemRepository repository;

	@InjectMocks
	private InventoryItemServiceImpl service;

	@Test
	void shouldFindTheItemAndTheIdByName() {
		when(repository.findById(ITEM.getId())).thenReturn(Optional.of(ITEM));
		when(repository.findIdByName("Filtro de óleo")).thenReturn(Optional.of(ITEM.getId()));

		assertThat(service.findInventoryItem(ITEM.getId())).contains(ITEM);
		assertThat(service.findInventoryItemIdByName("Filtro de óleo")).contains(ITEM.getId());
	}

	@Test
	void shouldTellWhetherTheItemIsInAnyServiceOrder() {
		UUID id = UUID.randomUUID();
		when(repository.isUsedInAnyServiceOrder(id)).thenReturn(true);

		assertThat(service.isUsedInAnyServiceOrder(id)).isTrue();
	}

	@Test
	void shouldSaveAndDelete() {
		when(repository.save(ITEM)).thenReturn(ITEM);

		assertThat(service.save(ITEM)).isSameAs(ITEM);
		service.delete(ITEM);

		verify(repository).delete(ITEM);
	}

	@Test
	void shouldSearch() {
		Page<InventoryItem> page = new Page<>(List.of(ITEM), Pagination.firstPage(), 1);
		when(repository.search(InventoryItemType.PART, "filtro", Pagination.firstPage())).thenReturn(page);

		assertThat(service.search(InventoryItemType.PART, "filtro", Pagination.firstPage())).isSameAs(page);
	}

}
