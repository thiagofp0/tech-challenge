package com.techchallenge.autorepair.infrastructure.plugin.repositories;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.techchallenge.autorepair.core.domain.base.query.pagination.Page;
import com.techchallenge.autorepair.core.domain.base.query.pagination.Pagination;
import com.techchallenge.autorepair.core.domain.entities.InventoryItem;
import com.techchallenge.autorepair.core.domain.enums.InventoryItemType;
import com.techchallenge.autorepair.core.repositories.InventoryItemRepository;
import com.techchallenge.autorepair.infrastructure.dto.database.InventoryItemDbModel;
import com.techchallenge.autorepair.infrastructure.mappers.InventoryItemMapper;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.core.simple.JdbcClient.StatementSpec;
import org.springframework.stereotype.Repository;

/**
 * Peças e insumos na tabela {@code inventory_item}. Os SQL ficam em {@code sql/}, no
 * mesmo pacote desta classe, em {@code src/main/resources}.
 * <p>
 * Atualização e exclusão conferem a versão lida (lock otimista, ADR-0009): se outra
 * operação mudou o item nesse meio-tempo, nada é gravado e sai uma
 * {@link OptimisticLockingFailureException} (409 na API).
 */
@Repository
public class JdbcInventoryItemRepositoryImpl implements InventoryItemRepository {

	private static final String FIND_BY_ID_SQL = load("find_inventory_item_by_id.sql");
	private static final String FIND_ID_BY_NAME_SQL = load("find_inventory_item_id_by_name.sql");
	private static final String IS_USED_IN_ANY_SERVICE_ORDER_SQL = load(
			"exists_service_order_inventory_item_by_inventory_item.sql");
	private static final String INSERT_SQL = load("insert_inventory_item.sql");
	private static final String UPDATE_SQL = load("update_inventory_item.sql");
	private static final String DELETE_SQL = load("delete_inventory_item.sql");
	private static final String SEARCH_SQL = load("search_inventory_items.sql");
	private static final String COUNT_SQL = load("count_inventory_items.sql");

	private final JdbcClient jdbcClient;

	public JdbcInventoryItemRepositoryImpl(JdbcClient jdbcClient) {
		this.jdbcClient = jdbcClient;
	}

	@Override
	public Optional<InventoryItem> findById(UUID id) {
		return jdbcClient.sql(FIND_BY_ID_SQL)
			.param("id", id)
			.query(InventoryItemDbModel.class)
			.optional()
			.map(InventoryItemMapper::toDomain);
	}

	@Override
	public Optional<UUID> findIdByName(String name) {
		return jdbcClient.sql(FIND_ID_BY_NAME_SQL).param("name", name).query(UUID.class).optional();
	}

	@Override
	public boolean isUsedInAnyServiceOrder(UUID id) {
		return jdbcClient.sql(IS_USED_IN_ANY_SERVICE_ORDER_SQL)
			.param("inventoryItemId", id)
			.query(Boolean.class)
			.single();
	}

	@Override
	public InventoryItem save(InventoryItem item) {
		if (item.getVersion() == null) {
			withItemParams(jdbcClient.sql(INSERT_SQL), item).update();
			return withVersion(item, 0L);
		}
		int updated = withItemParams(jdbcClient.sql(UPDATE_SQL), item).param("version", item.getVersion()).update();
		if (updated == 0) {
			throw conflict(item);
		}
		return withVersion(item, item.getVersion() + 1);
	}

	@Override
	public void delete(InventoryItem item) {
		int deleted = jdbcClient.sql(DELETE_SQL)
			.param("id", item.getId())
			.param("version", item.getVersion())
			.update();
		if (deleted == 0) {
			throw conflict(item);
		}
	}

	@Override
	public Page<InventoryItem> search(InventoryItemType type, String nameContains, Pagination pagination) {
		String typeName = type == null ? null : type.name();
		String namePattern = nameContains == null ? null : "%" + escapeLike(nameContains) + "%";
		List<InventoryItem> items = jdbcClient.sql(SEARCH_SQL)
			.param("type", typeName)
			.param("namePattern", namePattern)
			.param("limit", pagination.size())
			.param("offset", pagination.offset())
			.query(InventoryItemDbModel.class)
			.list()
			.stream()
			.map(InventoryItemMapper::toDomain)
			.toList();
		long total = jdbcClient.sql(COUNT_SQL)
			.param("type", typeName)
			.param("namePattern", namePattern)
			.query(Long.class)
			.single();
		return new Page<>(items, pagination, total);
	}

	private static StatementSpec withItemParams(StatementSpec statement, InventoryItem item) {
		return statement.param("id", item.getId())
			.param("name", item.getName())
			.param("description", item.getDescription())
			.param("type", item.getType().name())
			.param("unitOfMeasure", item.getUnitOfMeasure().name())
			.param("unitPrice", item.getUnitPrice().amount())
			.param("onHandQuantity", item.getOnHandQuantity().value())
			.param("reservedQuantity", item.getReservedQuantity().value());
	}

	private static InventoryItem withVersion(InventoryItem item, long version) {
		return new InventoryItem(item.getId(), item.getName(), item.getDescription(), item.getType(),
				item.getUnitOfMeasure(), item.getUnitPrice(), item.getOnHandQuantity(), item.getReservedQuantity(),
				version);
	}

	private static OptimisticLockingFailureException conflict(InventoryItem item) {
		return new OptimisticLockingFailureException(
				"InventoryItem " + item.getId() + " não está mais na versão " + item.getVersion());
	}

	/** O trecho pesquisado é literal: %, _ e \ não funcionam como curingas do LIKE. */
	private static String escapeLike(String text) {
		return text.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
	}

	private static String load(String file) {
		return SqlFiles.load(JdbcInventoryItemRepositoryImpl.class, "sql/" + file);
	}

}
