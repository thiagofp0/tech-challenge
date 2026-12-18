package com.techchallenge.autorepair.infrastructure.plugin.repositories;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.techchallenge.autorepair.core.domain.base.query.pagination.Page;
import com.techchallenge.autorepair.core.domain.base.query.pagination.Pagination;
import com.techchallenge.autorepair.core.domain.entities.Customer;
import com.techchallenge.autorepair.core.domain.valueobjects.CustomerDocument;
import com.techchallenge.autorepair.core.repositories.CustomerRepository;
import com.techchallenge.autorepair.infrastructure.dto.database.CustomerDbModel;
import com.techchallenge.autorepair.infrastructure.mappers.CustomerMapper;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.core.simple.JdbcClient.StatementSpec;
import org.springframework.stereotype.Repository;

/**
 * Clientes na tabela {@code customer}. Os SQL ficam em {@code sql/}, no mesmo pacote
 * desta classe, em {@code src/main/resources}.
 * <p>
 * Atualização e exclusão conferem a versão lida (lock otimista): se outra operação mudou
 * o cliente nesse meio-tempo, nada é gravado e sai uma
 * {@link OptimisticLockingFailureException} (409 na API).
 */
@Repository
public class JdbcCustomerRepositoryImpl implements CustomerRepository {

	private static final String FIND_BY_ID_SQL = load("find_customer_by_id.sql");
	private static final String FIND_ID_BY_DOCUMENT_SQL = load("find_customer_id_by_document.sql");
	private static final String HAS_ANY_SERVICE_ORDER_SQL = load("exists_service_order_by_customer.sql");
	private static final String HAS_ANY_VEHICLE_SQL = load("exists_vehicle_by_customer.sql");
	private static final String INSERT_SQL = load("insert_customer.sql");
	private static final String UPDATE_SQL = load("update_customer.sql");
	private static final String DELETE_SQL = load("delete_customer.sql");
	private static final String SEARCH_SQL = load("search_customers.sql");
	private static final String COUNT_SQL = load("count_customers.sql");

	private final JdbcClient jdbcClient;

	public JdbcCustomerRepositoryImpl(JdbcClient jdbcClient) {
		this.jdbcClient = jdbcClient;
	}

	@Override
	public Optional<Customer> findById(UUID id) {
		return jdbcClient.sql(FIND_BY_ID_SQL)
			.param("id", id)
			.query(CustomerDbModel.class)
			.optional()
			.map(CustomerMapper::toDomain);
	}

	@Override
	public Optional<UUID> findIdByDocument(CustomerDocument document) {
		return jdbcClient.sql(FIND_ID_BY_DOCUMENT_SQL)
			.param("documentType", document.type().name())
			.param("documentNumber", document.number())
			.query(UUID.class)
			.optional();
	}

	@Override
	public boolean hasAnyServiceOrder(UUID id) {
		return jdbcClient.sql(HAS_ANY_SERVICE_ORDER_SQL).param("customerId", id).query(Boolean.class).single();
	}

	@Override
	public boolean hasAnyVehicle(UUID id) {
		return jdbcClient.sql(HAS_ANY_VEHICLE_SQL).param("customerId", id).query(Boolean.class).single();
	}

	@Override
	public Customer save(Customer customer) {
		if (customer.getVersion() == null) {
			withCustomerParams(jdbcClient.sql(INSERT_SQL), customer).update();
			return withVersion(customer, 0L);
		}
		int updated = withCustomerParams(jdbcClient.sql(UPDATE_SQL), customer)
			.param("version", customer.getVersion())
			.update();
		if (updated == 0) {
			throw conflict(customer);
		}
		return withVersion(customer, customer.getVersion() + 1);
	}

	@Override
	public void delete(Customer customer) {
		int deleted = jdbcClient.sql(DELETE_SQL)
			.param("id", customer.getId())
			.param("version", customer.getVersion())
			.update();
		if (deleted == 0) {
			throw conflict(customer);
		}
	}

	@Override
	public Page<Customer> search(String nameContains, CustomerDocument document, Pagination pagination) {
		String namePattern = LikePatterns.contains(nameContains);
		String documentType = document == null ? null : document.type().name();
		String documentNumber = document == null ? null : document.number();
		List<Customer> customers = jdbcClient.sql(SEARCH_SQL)
			.param("documentType", documentType)
			.param("documentNumber", documentNumber)
			.param("namePattern", namePattern)
			.param("limit", pagination.size())
			.param("offset", pagination.offset())
			.query(CustomerDbModel.class)
			.list()
			.stream()
			.map(CustomerMapper::toDomain)
			.toList();
		long total = jdbcClient.sql(COUNT_SQL)
			.param("documentType", documentType)
			.param("documentNumber", documentNumber)
			.param("namePattern", namePattern)
			.query(Long.class)
			.single();
		return new Page<>(customers, pagination, total);
	}

	private static StatementSpec withCustomerParams(StatementSpec statement, Customer customer) {
		return statement.param("id", customer.getId())
			.param("name", customer.getName())
			.param("documentType", customer.getDocument().type().name())
			.param("documentNumber", customer.getDocument().number())
			.param("email", customer.getEmail().value())
			.param("phone", customer.getPhone().value());
	}

	private static Customer withVersion(Customer customer, long version) {
		return new Customer(customer.getId(), customer.getName(), customer.getDocument(), customer.getEmail(),
				customer.getPhone(), version);
	}

	private static OptimisticLockingFailureException conflict(Customer customer) {
		return new OptimisticLockingFailureException(
				"Customer " + customer.getId() + " não está mais na versão " + customer.getVersion());
	}

	private static String load(String file) {
		return SqlFiles.load(JdbcCustomerRepositoryImpl.class, "sql/" + file);
	}

}
