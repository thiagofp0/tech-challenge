package com.techchallenge.autorepair.infrastructure.plugin.repositories;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.util.UUID;

import com.techchallenge.autorepair.core.domain.base.query.pagination.Page;
import com.techchallenge.autorepair.core.domain.base.query.pagination.Pagination;
import com.techchallenge.autorepair.core.domain.entities.InventoryItem;
import com.techchallenge.autorepair.core.domain.enums.InventoryItemType;
import com.techchallenge.autorepair.core.domain.enums.UnitOfMeasure;
import com.techchallenge.autorepair.core.domain.valueobjects.Money;
import com.techchallenge.autorepair.core.domain.valueobjects.Quantity;
import com.techchallenge.autorepair.infrastructure.plugin.config.database.PostgresTestcontainersConfig;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jdbc.test.autoconfigure.DataJdbcTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.jdbc.core.simple.JdbcClient;

/**
 * Persistência das peças e insumos num PostgreSQL real (Testcontainers). Cada teste
 * roda numa transação desfeita no fim; mesmo assim, os nomes levam um prefixo único,
 * porque outros testes gravam itens no mesmo banco.
 */
@DataJdbcTest
@Import({ PostgresTestcontainersConfig.class, JdbcInventoryItemRepositoryImpl.class })
class JdbcInventoryItemRepositoryImplTest {

	private static final Money PRICE = Money.of(new BigDecimal("39.905"));

	@Autowired
	private JdbcInventoryItemRepositoryImpl repository;

	@Autowired
	private JdbcClient jdbcClient;

	private String prefix;

	@BeforeEach
	void uniquePrefix() {
		prefix = "t" + UUID.randomUUID().toString().substring(0, 8) + " ";
	}

	@Test
	void shouldInsertANewItemWithVersionZeroAndFindIt() {
		InventoryItem item = InventoryItem.register(prefix + "Óleo 5W30", "Sintético", InventoryItemType.SUPPLY,
				UnitOfMeasure.LITER, PRICE);

		InventoryItem saved = repository.save(item);

		assertThat(saved.getVersion()).isZero();
		InventoryItem found = repository.findById(item.getId()).orElseThrow();
		assertThat(found.getName()).isEqualTo(prefix + "Óleo 5W30");
		assertThat(found.getDescription()).isEqualTo("Sintético");
		assertThat(found.getType()).isEqualTo(InventoryItemType.SUPPLY);
		assertThat(found.getUnitOfMeasure()).isEqualTo(UnitOfMeasure.LITER);
		assertThat(found.getUnitPrice()).isEqualTo(PRICE);
		assertThat(found.getOnHandQuantity()).isEqualTo(Quantity.zero());
		assertThat(found.getReservedQuantity()).isEqualTo(Quantity.zero());
		assertThat(found.getVersion()).isZero();
	}

	@Test
	void shouldNotFindAnUnknownItem() {
		assertThat(repository.findById(UUID.randomUUID())).isEmpty();
	}

	@Test
	void shouldUpdateAndIncrementTheVersion() {
		InventoryItem saved = repository.save(item("Filtro de óleo"));
		InventoryItem changed = new InventoryItem(saved.getId(), prefix + "Filtro de ar", null, InventoryItemType.PART,
				UnitOfMeasure.UNIT, Money.of(BigDecimal.TEN), Quantity.of(12), Quantity.of(2), saved.getVersion());

		assertThat(repository.save(changed).getVersion()).isEqualTo(1L);

		InventoryItem found = repository.findById(saved.getId()).orElseThrow();
		assertThat(found.getName()).isEqualTo(prefix + "Filtro de ar");
		assertThat(found.getDescription()).isNull();
		assertThat(found.getUnitPrice()).isEqualTo(Money.of(BigDecimal.TEN));
		assertThat(found.getOnHandQuantity()).isEqualTo(Quantity.of(12));
		assertThat(found.getReservedQuantity()).isEqualTo(Quantity.of(2));
		assertThat(found.getVersion()).isEqualTo(1L);
	}

	@Test
	void shouldNotUpdateFromAStaleVersion() {
		InventoryItem saved = repository.save(item("Filtro de óleo"));
		repository.save(saved);

		assertThatThrownBy(() -> repository.save(saved)).isInstanceOf(OptimisticLockingFailureException.class);
	}

	@Test
	void shouldDeleteTheItem() {
		InventoryItem saved = repository.save(item("Filtro de óleo"));

		repository.delete(saved);

		assertThat(repository.findById(saved.getId())).isEmpty();
	}

	@Test
	void shouldNotDeleteFromAStaleVersion() {
		InventoryItem saved = repository.save(item("Filtro de óleo"));
		repository.save(saved);

		assertThatThrownBy(() -> repository.delete(saved)).isInstanceOf(OptimisticLockingFailureException.class);
		assertThat(repository.findById(saved.getId())).isPresent();
	}

	@Test
	void shouldFindTheIdByNameIgnoringCase() {
		InventoryItem saved = repository.save(item("Filtro de Óleo"));

		assertThat(repository.findIdByName((prefix + "FILTRO DE ÓLEO").toLowerCase())).contains(saved.getId());
		assertThat(repository.findIdByName(prefix + "Filtro de ar")).isEmpty();
	}

	@Test
	void shouldNotInsertTwoItemsWithTheSameNameIgnoringCase() {
		repository.save(item("Filtro de óleo"));

		assertThatThrownBy(() -> repository.save(item("FILTRO DE ÓLEO"))).isInstanceOf(DuplicateKeyException.class);
	}

	@Test
	void shouldTellWhetherTheItemIsInAnyServiceOrder() {
		InventoryItem inOrder = repository.save(item("Pastilha de freio"));
		InventoryItem notInOrder = repository.save(item("Palheta"));
		ServiceOrderTestFixtures.insertServiceOrderWithInventoryItem(jdbcClient, inOrder.getId());

		assertThat(repository.isUsedInAnyServiceOrder(inOrder.getId())).isTrue();
		assertThat(repository.isUsedInAnyServiceOrder(notInOrder.getId())).isFalse();
	}

	@Test
	void shouldSearchByNameIgnoringCaseOrderedByName() {
		repository.save(item("Filtro de óleo"));
		repository.save(item("Amortecedor"));
		repository.save(item("filtro de ar"));

		Page<InventoryItem> page = repository.search(null, prefix + "FILTRO", Pagination.firstPage());

		assertThat(page.items()).extracting(InventoryItem::getName)
			.containsExactly(prefix + "filtro de ar", prefix + "Filtro de óleo");
		assertThat(page.totalItems()).isEqualTo(2);
	}

	@Test
	void shouldSearchByTypeAndName() {
		repository.save(item("Filtro de óleo"));
		repository.save(InventoryItem.register(prefix + "Óleo de motor", null, InventoryItemType.SUPPLY,
				UnitOfMeasure.LITER, PRICE));

		Page<InventoryItem> page = repository.search(InventoryItemType.SUPPLY, prefix, Pagination.firstPage());

		assertThat(page.items()).extracting(InventoryItem::getName).containsExactly(prefix + "Óleo de motor");
		assertThat(page.totalItems()).isEqualTo(1);
	}

	@Test
	void shouldPaginateKeepingTheTotal() {
		for (String name : new String[] { "A", "B", "C", "D", "E" }) {
			repository.save(item(name));
		}

		Page<InventoryItem> secondPage = repository.search(null, prefix, new Pagination(1, 2));
		Page<InventoryItem> beyondTheEnd = repository.search(null, prefix, new Pagination(5, 2));

		assertThat(secondPage.items()).extracting(InventoryItem::getName).containsExactly(prefix + "C", prefix + "D");
		assertThat(secondPage.totalItems()).isEqualTo(5);
		assertThat(secondPage.totalPages()).isEqualTo(3);
		assertThat(beyondTheEnd.items()).isEmpty();
		assertThat(beyondTheEnd.totalItems()).isEqualTo(5);
	}

	@Test
	void shouldTreatLikeWildcardsAsLiteralText() {
		repository.save(item("100% algodão"));
		repository.save(item("1000 arruelas"));
		repository.save(item("Peça_A"));
		repository.save(item("PeçaXA"));

		assertThat(repository.search(null, prefix + "100%", Pagination.firstPage()).items())
			.extracting(InventoryItem::getName)
			.containsExactly(prefix + "100% algodão");
		assertThat(repository.search(null, prefix + "Peça_", Pagination.firstPage()).items())
			.extracting(InventoryItem::getName)
			.containsExactly(prefix + "Peça_A");
	}

	private InventoryItem item(String name) {
		return InventoryItem.register(prefix + name, null, InventoryItemType.PART, UnitOfMeasure.UNIT, PRICE);
	}

}
