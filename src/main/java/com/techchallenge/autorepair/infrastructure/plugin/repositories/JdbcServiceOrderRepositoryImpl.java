package com.techchallenge.autorepair.infrastructure.plugin.repositories;

import static com.techchallenge.autorepair.infrastructure.mappers.ServiceOrderMapper.toTimestamp;

import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import com.techchallenge.autorepair.core.domain.base.query.pagination.Page;
import com.techchallenge.autorepair.core.domain.base.query.pagination.Pagination;
import com.techchallenge.autorepair.core.domain.entities.Quote;
import com.techchallenge.autorepair.core.domain.entities.ServiceOrder;
import com.techchallenge.autorepair.core.domain.entities.ServiceOrderInventoryItem;
import com.techchallenge.autorepair.core.domain.entities.ServiceOrderRepairJob;
import com.techchallenge.autorepair.core.domain.entities.ServiceOrderStatusChange;
import com.techchallenge.autorepair.core.domain.enums.ServiceOrderStatus;
import com.techchallenge.autorepair.core.domain.results.AverageExecutionTimeResult;
import com.techchallenge.autorepair.core.domain.results.ServiceOrderSummaryResult;
import com.techchallenge.autorepair.core.domain.valueobjects.Period;
import com.techchallenge.autorepair.core.repositories.ServiceOrderRepository;
import com.techchallenge.autorepair.infrastructure.dto.database.AverageExecutionTimeDbModel;
import com.techchallenge.autorepair.infrastructure.dto.database.QuoteDbModel;
import com.techchallenge.autorepair.infrastructure.dto.database.ServiceOrderDbModel;
import com.techchallenge.autorepair.infrastructure.dto.database.ServiceOrderInventoryItemDbModel;
import com.techchallenge.autorepair.infrastructure.dto.database.ServiceOrderRepairJobDbModel;
import com.techchallenge.autorepair.infrastructure.dto.database.ServiceOrderStatusChangeDbModel;
import com.techchallenge.autorepair.infrastructure.dto.database.ServiceOrderSummaryDbModel;
import com.techchallenge.autorepair.infrastructure.mappers.ServiceOrderMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.core.simple.JdbcClient.StatementSpec;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Ordens de serviço nas tabelas {@code service_order}, {@code service_order_service},
 * {@code service_order_inventory_item}, {@code quote} e {@code service_order_status_history}.
 * Os SQL ficam em {@code sql/}, no mesmo pacote desta classe, em {@code src/main/resources}.
 * <p>
 * O agregado é lido e gravado inteiro (ADR-0003). Ao gravar, a raiz é inserida ou
 * atualizada conferindo a versão lida (lock otimista): se outra operação mudou a OS nesse
 * meio-tempo, nada é gravado e sai uma {@link OptimisticLockingFailureException} (409 na
 * API). Depois, os serviços e as peças/insumos são apagados e regravados, como o Spring
 * Data JDBC faz com os filhos de um agregado, o orçamento é inserido ou atualizado e as
 * transições novas do histórico de status são inseridas: o histórico só cresce, e as
 * linhas já gravadas ficam como estão (issue #35). Tudo numa transação só. O hash do token
 * de decisão do orçamento não faz parte do domínio: é gravado à parte e preservado quando
 * o orçamento é atualizado (ADR-0026).
 */
@Repository
@RequiredArgsConstructor
public class JdbcServiceOrderRepositoryImpl implements ServiceOrderRepository {

	private static final String FIND_BY_ID_SQL = load("find_service_order_by_id.sql");
	private static final String FIND_REPAIR_JOBS_SQL = load("find_service_order_repair_jobs.sql");
	private static final String FIND_INVENTORY_ITEMS_SQL = load("find_service_order_inventory_items.sql");
	private static final String FIND_QUOTE_SQL = load("find_quote_by_service_order.sql");
	private static final String FIND_STATUS_HISTORY_SQL = load("find_service_order_status_history.sql");
	private static final String INSERT_STATUS_CHANGE_SQL = load("insert_service_order_status_change.sql");
	private static final String INSERT_SQL = load("insert_service_order.sql");
	private static final String UPDATE_SQL = load("update_service_order.sql");
	private static final String DELETE_REPAIR_JOBS_SQL = load("delete_service_order_repair_jobs.sql");
	private static final String DELETE_INVENTORY_ITEMS_SQL = load("delete_service_order_inventory_items.sql");
	private static final String INSERT_REPAIR_JOB_SQL = load("insert_service_order_repair_job.sql");
	private static final String INSERT_INVENTORY_ITEM_SQL = load("insert_service_order_inventory_item.sql");
	private static final String UPSERT_QUOTE_SQL = load("upsert_quote.sql");
	private static final String DELETE_QUOTE_SQL = load("delete_quote.sql");
	private static final String UPDATE_QUOTE_DECISION_TOKEN_HASH_SQL = load("update_quote_decision_token_hash.sql");
	private static final String HAS_OPEN_SERVICE_ORDER_SQL = load("exists_open_service_order_by_vehicle.sql");
	private static final String SEARCH_SQL = load("search_service_orders.sql");
	private static final String COUNT_SQL = load("count_service_orders.sql");
	private static final String FIND_BY_CUSTOMER_AND_VEHICLE_SQL = load("find_service_orders_by_customer_and_vehicle.sql");
	private static final String CALCULATE_AVERAGE_EXECUTION_TIME_SQL = load("calculate_average_execution_time.sql");
	private static final String FIND_ID_BY_QUOTE_DECISION_TOKEN_HASH_SQL = load(
			"find_service_order_id_by_quote_decision_token_hash.sql");

	private final JdbcClient jdbcClient;

	@Override
	@Transactional(readOnly = true)
	public Optional<ServiceOrder> findById(UUID id) {
		return jdbcClient.sql(FIND_BY_ID_SQL)
			.param("id", id)
			.query(ServiceOrderDbModel.class)
			.optional()
			.map(this::loadAggregate);
	}

	@Override
	public boolean hasOpenServiceOrder(UUID vehicleId) {
		return jdbcClient.sql(HAS_OPEN_SERVICE_ORDER_SQL)
			.param("vehicleId", vehicleId)
			.param("deliveredStatus", ServiceOrderStatus.DELIVERED.name())
			.query(Boolean.class)
			.single();
	}

	@Override
	@Transactional
	public ServiceOrder save(ServiceOrder serviceOrder) {
		long newVersion;
		if (serviceOrder.getVersion() == null) {
			withRootParams(jdbcClient.sql(INSERT_SQL), serviceOrder).param("customerId", serviceOrder.getCustomerId())
				.param("vehicleId", serviceOrder.getVehicleId())
				.param("openedAt", toTimestamp(serviceOrder.getOpenedAt()))
				.update();
			newVersion = 0L;
		}
		else {
			int updated = withRootParams(jdbcClient.sql(UPDATE_SQL), serviceOrder)
				.param("version", serviceOrder.getVersion())
				.update();
			if (updated == 0) {
				throw conflict(serviceOrder);
			}
			newVersion = serviceOrder.getVersion() + 1;
		}
		saveRepairJobs(serviceOrder);
		saveInventoryItems(serviceOrder);
		saveQuote(serviceOrder);
		saveStatusHistory(serviceOrder);
		return withVersion(serviceOrder, newVersion);
	}

	@Override
	@Transactional
	public void saveQuoteDecisionTokenHash(UUID serviceOrderId, String tokenHash) {
		int updated = jdbcClient.sql(UPDATE_QUOTE_DECISION_TOKEN_HASH_SQL)
			.param("serviceOrderId", serviceOrderId)
			.param("tokenHash", tokenHash)
			.update();
		if (updated == 0) {
			throw new IllegalStateException("A OS " + serviceOrderId + " não tem orçamento para receber o token.");
		}
	}

	@Override
	public Optional<UUID> findIdByQuoteDecisionTokenHash(String tokenHash) {
		return jdbcClient.sql(FIND_ID_BY_QUOTE_DECISION_TOKEN_HASH_SQL)
			.param("tokenHash", tokenHash)
			.query(UUID.class)
			.optional();
	}

	@Override
	public Page<ServiceOrderSummaryResult> search(Set<ServiceOrderStatus> statuses, UUID customerId, UUID vehicleId,
			Pagination pagination) {
		// Sem filtro de status, todos: assim o IN da consulta nunca fica vazio
		List<String> statusNames = (statuses.isEmpty() ? EnumSet.allOf(ServiceOrderStatus.class) : statuses).stream()
			.map(ServiceOrderStatus::name)
			.toList();
		List<ServiceOrderSummaryResult> orders = jdbcClient.sql(SEARCH_SQL)
			.param("statuses", statusNames)
			.param("customerId", customerId)
			.param("vehicleId", vehicleId)
			.param("limit", pagination.size())
			.param("offset", pagination.offset())
			.query(ServiceOrderSummaryDbModel.class)
			.list()
			.stream()
			.map(ServiceOrderMapper::toDomain)
			.toList();
		long total = jdbcClient.sql(COUNT_SQL)
			.param("statuses", statusNames)
			.param("customerId", customerId)
			.param("vehicleId", vehicleId)
			.query(Long.class)
			.single();
		return new Page<>(orders, pagination, total);
	}

	@Override
	public List<ServiceOrder> findByCustomerAndVehicle(UUID customerId, UUID vehicleId) {
		// Um veículo tem poucas OS: cada uma é carregada inteira, com as linhas e o histórico
		return jdbcClient.sql(FIND_BY_CUSTOMER_AND_VEHICLE_SQL)
			.param("customerId", customerId)
			.param("vehicleId", vehicleId)
			.query(ServiceOrderDbModel.class)
			.list()
			.stream()
			.map(this::loadAggregate)
			.toList();
	}

	@Override
	public AverageExecutionTimeResult calculateAverageExecutionTime(Period period) {
		return ServiceOrderMapper.toDomain(jdbcClient.sql(CALCULATE_AVERAGE_EXECUTION_TIME_SQL)
			.param("startsAt", toTimestamp(period.startsAt().orElse(null)))
			.param("endsBefore", toTimestamp(period.endsBefore().orElse(null)))
			.query(AverageExecutionTimeDbModel.class)
			.single());
	}

	private ServiceOrder loadAggregate(ServiceOrderDbModel row) {
		List<ServiceOrderRepairJobDbModel> repairJobs = jdbcClient.sql(FIND_REPAIR_JOBS_SQL)
			.param("serviceOrderId", row.id())
			.query(ServiceOrderRepairJobDbModel.class)
			.list();
		List<ServiceOrderInventoryItemDbModel> inventoryItems = jdbcClient.sql(FIND_INVENTORY_ITEMS_SQL)
			.param("serviceOrderId", row.id())
			.query(ServiceOrderInventoryItemDbModel.class)
			.list();
		QuoteDbModel quote = jdbcClient.sql(FIND_QUOTE_SQL)
			.param("serviceOrderId", row.id())
			.query(QuoteDbModel.class)
			.optional()
			.orElse(null);
		List<ServiceOrderStatusChangeDbModel> statusHistory = jdbcClient.sql(FIND_STATUS_HISTORY_SQL)
			.param("serviceOrderId", row.id())
			.query(ServiceOrderStatusChangeDbModel.class)
			.list();
		return ServiceOrderMapper.toDomain(row, repairJobs, inventoryItems, quote, statusHistory);
	}

	/** Insere as transições que ainda não estão gravadas; as gravadas não mudam. */
	private void saveStatusHistory(ServiceOrder serviceOrder) {
		for (ServiceOrderStatusChange change : serviceOrder.getStatusHistory()) {
			jdbcClient.sql(INSERT_STATUS_CHANGE_SQL)
				.param("id", change.getId())
				.param("serviceOrderId", serviceOrder.getId())
				.param("fromStatus", change.getFromStatus() == null ? null : change.getFromStatus().name())
				.param("toStatus", change.getToStatus().name())
				.param("changedAt", toTimestamp(change.getChangedAt()))
				.param("changedBy", change.getChangedBy())
				.update();
		}
	}

	private void saveRepairJobs(ServiceOrder serviceOrder) {
		jdbcClient.sql(DELETE_REPAIR_JOBS_SQL).param("serviceOrderId", serviceOrder.getId()).update();
		for (ServiceOrderRepairJob job : serviceOrder.getRepairJobs()) {
			jdbcClient.sql(INSERT_REPAIR_JOB_SQL)
				.param("id", job.getId())
				.param("serviceOrderId", serviceOrder.getId())
				.param("repairJobId", job.getRepairJobId())
				.param("serviceName", job.getName())
				.param("unitPrice", job.getUnitPrice().amount())
				.param("quantity", job.getQuantity())
				.param("requestedByCustomer", job.isRequestedByCustomer())
				.param("addedAt", toTimestamp(job.getAddedAt()))
				.update();
		}
	}

	private void saveInventoryItems(ServiceOrder serviceOrder) {
		jdbcClient.sql(DELETE_INVENTORY_ITEMS_SQL).param("serviceOrderId", serviceOrder.getId()).update();
		for (ServiceOrderInventoryItem item : serviceOrder.getInventoryItems()) {
			jdbcClient.sql(INSERT_INVENTORY_ITEM_SQL)
				.param("id", item.getId())
				.param("serviceOrderId", serviceOrder.getId())
				.param("inventoryItemId", item.getInventoryItemId())
				.param("itemName", item.getName())
				.param("unitPrice", item.getUnitPrice().amount())
				.param("reservedQuantity", item.getReservedQuantity().value())
				.param("usedQuantity", item.getUsedQuantity() == null ? null : item.getUsedQuantity().value())
				.param("usageStatus", item.getUsageStatus().name())
				.param("addedAt", toTimestamp(item.getAddedAt()))
				.param("resolvedAt", toTimestamp(item.getResolvedAt()))
				.update();
		}
	}

	private void saveQuote(ServiceOrder serviceOrder) {
		Optional<Quote> quote = serviceOrder.getQuote();
		if (quote.isEmpty()) {
			jdbcClient.sql(DELETE_QUOTE_SQL).param("serviceOrderId", serviceOrder.getId()).update();
			return;
		}
		Quote current = quote.get();
		jdbcClient.sql(UPSERT_QUOTE_SQL)
			.param("serviceOrderId", serviceOrder.getId())
			.param("servicesTotal", current.getServicesTotal().amount())
			.param("partsTotal", current.getPartsTotal().amount())
			.param("totalAmount", current.getTotalAmount().amount())
			.param("status", current.getStatus().name())
			.param("generatedAt", toTimestamp(current.getGeneratedAt()))
			.param("decidedAt", toTimestamp(current.getDecidedAt()))
			.update();
	}

	/** Colunas que o insert e o update gravam; cliente, veículo e abertura só no insert. */
	private static StatementSpec withRootParams(StatementSpec statement, ServiceOrder serviceOrder) {
		return statement.param("id", serviceOrder.getId())
			.param("mechanicId", serviceOrder.getMechanicId())
			.param("status", serviceOrder.getStatus().name())
			.param("notes", serviceOrder.getNotes())
			.param("diagnosisStartedAt", toTimestamp(serviceOrder.getDiagnosisStartedAt()))
			.param("diagnosisFinishedAt", toTimestamp(serviceOrder.getDiagnosisFinishedAt()))
			.param("executionStartedAt", toTimestamp(serviceOrder.getExecutionStartedAt()))
			.param("executionFinishedAt", toTimestamp(serviceOrder.getExecutionFinishedAt()))
			.param("finishedAt", toTimestamp(serviceOrder.getFinishedAt()))
			.param("deliveredAt", toTimestamp(serviceOrder.getDeliveredAt()));
	}

	private static ServiceOrder withVersion(ServiceOrder order, long version) {
		return new ServiceOrder(order.getId(), order.getCustomerId(), order.getVehicleId(), order.getMechanicId(),
				order.getStatus(), order.getNotes(), order.getOpenedAt(), order.getDiagnosisStartedAt(),
				order.getDiagnosisFinishedAt(), order.getExecutionStartedAt(), order.getExecutionFinishedAt(),
				order.getFinishedAt(), order.getDeliveredAt(), order.getRepairJobs(), order.getInventoryItems(),
				order.getQuote().orElse(null), order.getStatusHistory(), version);
	}

	private static OptimisticLockingFailureException conflict(ServiceOrder serviceOrder) {
		return new OptimisticLockingFailureException(
				"ServiceOrder " + serviceOrder.getId() + " não está mais na versão " + serviceOrder.getVersion());
	}

	private static String load(String file) {
		return SqlFiles.load(JdbcServiceOrderRepositoryImpl.class, "sql/" + file);
	}

}
