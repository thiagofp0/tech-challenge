package com.techchallenge.autorepair.infrastructure.plugin.repositories;

import java.math.BigDecimal;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

import com.techchallenge.autorepair.core.domain.enums.DocumentType;
import com.techchallenge.autorepair.core.domain.enums.EmployeeRole;
import com.techchallenge.autorepair.core.domain.enums.InventoryItemType;
import com.techchallenge.autorepair.core.domain.enums.InventoryItemUsageStatus;
import com.techchallenge.autorepair.core.domain.enums.ServiceOrderStatus;
import com.techchallenge.autorepair.core.domain.enums.UnitOfMeasure;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;

/**
 * Monta no banco uma OS com uma peça/insumo ou com um serviço do catálogo, para os testes
 * que dependem de "o item aparece em alguma OS" (ADR-0009) ou "o serviço aparece em
 * alguma OS" (issue #20). As linhas são inseridas direto, sem passar pelo agregado
 * {@code ServiceOrder}: esses testes só precisam de "existe uma OS", e uma OS recebida
 * com peça/serviço nem seria um estado válido do agregado. Documento e placa são
 * aleatórios para não colidir com outros testes no banco compartilhado.
 */
@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class ServiceOrderTestFixtures {

	/** Os nomes têm "fixture" para não encobrir, no classpath dos testes, o SQL de produção. */
	private static final String INSERT_CUSTOMER_SQL = load("insert_fixture_customer.sql");
	private static final String INSERT_VEHICLE_SQL = load("insert_fixture_vehicle.sql");
	private static final String INSERT_EMPLOYEE_SQL = load("insert_fixture_employee.sql");
	private static final String INSERT_REPAIR_JOB_SQL = load("insert_fixture_repair_job.sql");
	private static final String DEACTIVATE_REPAIR_JOB_SQL = load("deactivate_fixture_repair_job.sql");
	private static final String INSERT_INVENTORY_ITEM_SQL = load("insert_fixture_inventory_item.sql");
	private static final String INSERT_SERVICE_ORDER_SQL = load("insert_fixture_service_order.sql");
	private static final String FIND_SERVICE_ORDER_CUSTOMER_ID_SQL = load(
			"find_fixture_service_order_customer_id.sql");
	private static final String INSERT_SERVICE_ORDER_INVENTORY_ITEM_SQL = load(
			"insert_fixture_service_order_inventory_item.sql");
	private static final String INSERT_SERVICE_ORDER_SERVICE_SQL = load("insert_fixture_service_order_service.sql");
	private static final String BUMP_SERVICE_ORDER_VERSION_SQL = load("bump_fixture_service_order_version.sql");
	private static final String FIND_QUOTE_DECISION_TOKEN_HASH_SQL = load(
			"find_fixture_quote_decision_token_hash.sql");

	/** Cria cliente, veículo e OS, e reserva uma unidade do item nessa OS. */
	public static UUID insertServiceOrderWithInventoryItem(JdbcClient jdbcClient, UUID inventoryItemId) {
		UUID serviceOrderId = insertServiceOrder(jdbcClient);
		jdbcClient.sql(INSERT_SERVICE_ORDER_INVENTORY_ITEM_SQL)
			.param("id", UUID.randomUUID())
			.param("serviceOrderId", serviceOrderId)
			.param("inventoryItemId", inventoryItemId)
			.param("itemName", "Item da OS")
			.param("unitPrice", BigDecimal.TEN)
			.param("reservedQuantity", BigDecimal.ONE)
			.param("usageStatus", InventoryItemUsageStatus.RESERVED.name())
			.update();
		return serviceOrderId;
	}

	/** Cria cliente, veículo e OS, e adiciona o serviço do catálogo à OS como solicitado pelo cliente. */
	public static UUID insertServiceOrderWithRepairJob(JdbcClient jdbcClient, UUID repairJobId) {
		UUID serviceOrderId = insertServiceOrder(jdbcClient);
		jdbcClient.sql(INSERT_SERVICE_ORDER_SERVICE_SQL)
			.param("id", UUID.randomUUID())
			.param("serviceOrderId", serviceOrderId)
			.param("repairJobId", repairJobId)
			.param("serviceName", "Serviço da OS")
			.param("unitPrice", BigDecimal.TEN)
			.param("requestedByCustomer", true)
			.update();
		return serviceOrderId;
	}

	/** Cria cliente, veículo e uma OS recebida. */
	private static UUID insertServiceOrder(JdbcClient jdbcClient) {
		return insertServiceOrder(jdbcClient, insertCustomer(jdbcClient));
	}

	/** Cria um cliente com CPF aleatório e devolve o id. */
	public static UUID insertCustomer(JdbcClient jdbcClient) {
		return insertCustomer(jdbcClient, randomCpf());
	}

	/** Cria um cliente com o CPF informado (só dígitos) e devolve o id. */
	public static UUID insertCustomer(JdbcClient jdbcClient, String cpf) {
		UUID customerId = UUID.randomUUID();
		jdbcClient.sql(INSERT_CUSTOMER_SQL)
			.param("id", customerId)
			.param("documentType", DocumentType.CPF.name())
			.param("documentNumber", cpf)
			.update();
		return customerId;
	}

	/**
	 * CPF aleatório com dígitos verificadores válidos, para o cliente do fixture poder ser
	 * lido pelo domínio (o {@code CustomerDocument} recusa CPF inválido).
	 */
	public static String randomCpf() {
		ThreadLocalRandom random = ThreadLocalRandom.current();
		int[] digits = new int[11];
		for (int i = 0; i < 9; i++) {
			digits[i] = random.nextInt(10);
		}
		digits[0] = 1 + random.nextInt(9);
		digits[9] = cpfCheckDigit(digits, 9);
		digits[10] = cpfCheckDigit(digits, 10);
		StringBuilder cpf = new StringBuilder();
		for (int digit : digits) {
			cpf.append(digit);
		}
		return cpf.toString();
	}

	private static int cpfCheckDigit(int[] digits, int length) {
		int sum = 0;
		for (int i = 0; i < length; i++) {
			sum += digits[i] * (length + 1 - i);
		}
		int remainder = sum % 11;
		return remainder < 2 ? 0 : 11 - remainder;
	}

	/** Placa aleatória no padrão antigo (ABC1234), para não colidir com outros testes no banco compartilhado. */
	public static String randomLicensePlate() {
		ThreadLocalRandom random = ThreadLocalRandom.current();
		return randomLetters(random, 3) + String.format("%04d", random.nextInt(10_000));
	}

	/** Cria um veículo do cliente, que já deve existir. */
	public static UUID insertVehicle(JdbcClient jdbcClient, UUID customerId) {
		return insertVehicle(jdbcClient, customerId, randomLicensePlate());
	}

	/** Cria um veículo do cliente, que já deve existir, com a placa informada (maiúsculas, sem hífen). */
	public static UUID insertVehicle(JdbcClient jdbcClient, UUID customerId, String licensePlate) {
		UUID vehicleId = UUID.randomUUID();
		jdbcClient.sql(INSERT_VEHICLE_SQL)
			.param("id", vehicleId)
			.param("customerId", customerId)
			.param("licensePlate", licensePlate)
			.update();
		return vehicleId;
	}

	/** Cria um veículo do cliente, que já deve existir, e uma OS recebida para esse veículo. */
	public static UUID insertServiceOrder(JdbcClient jdbcClient, UUID customerId) {
		return insertServiceOrder(jdbcClient, customerId, insertVehicle(jdbcClient, customerId));
	}

	/** Cria uma OS recebida para o veículo do cliente; os dois já devem existir. */
	public static UUID insertServiceOrder(JdbcClient jdbcClient, UUID customerId, UUID vehicleId) {
		UUID serviceOrderId = UUID.randomUUID();
		jdbcClient.sql(INSERT_SERVICE_ORDER_SQL)
			.param("id", serviceOrderId)
			.param("customerId", customerId)
			.param("vehicleId", vehicleId)
			.param("status", ServiceOrderStatus.RECEIVED.name())
			.update();
		return serviceOrderId;
	}

	/** Cliente atendido na OS, como ficou gravado nela. */
	public static UUID serviceOrderCustomerId(JdbcClient jdbcClient, UUID serviceOrderId) {
		return jdbcClient.sql(FIND_SERVICE_ORDER_CUSTOMER_ID_SQL).param("id", serviceOrderId).query(UUID.class).single();
	}

	/**
	 * Simula outra operação que grava a OS entre a leitura e a gravação de um comando: a
	 * versão avança, e a gravação do comando é recusada pelo lock otimista (ADR-0024).
	 */
	public static void simulateConcurrentChange(JdbcClient jdbcClient, UUID serviceOrderId) {
		jdbcClient.sql(BUMP_SERVICE_ORDER_VERSION_SQL).param("id", serviceOrderId).update();
	}

	/** Hash do token de decisão gravado no orçamento da OS, que o domínio não carrega; nulo se não há. */
	public static String quoteDecisionTokenHash(JdbcClient jdbcClient, UUID serviceOrderId) {
		return jdbcClient.sql(FIND_QUOTE_DECISION_TOKEN_HASH_SQL)
			.param("serviceOrderId", serviceOrderId)
			.query(String.class)
			.optional()
			.orElse(null);
	}

	/** Cria um funcionário com o papel de mecânico e devolve o id. */
	public static UUID insertMechanic(JdbcClient jdbcClient) {
		return insertEmployee(jdbcClient, EmployeeRole.MECHANIC);
	}

	/**
	 * Cria um funcionário com o papel de atendente e devolve o id: quem abre a OS fica no
	 * histórico de status, que só aceita funcionários cadastrados (issue #35).
	 */
	public static UUID insertAttendant(JdbcClient jdbcClient) {
		return insertEmployee(jdbcClient, EmployeeRole.ATTENDANT);
	}

	private static UUID insertEmployee(JdbcClient jdbcClient, EmployeeRole role) {
		UUID id = UUID.randomUUID();
		jdbcClient.sql(INSERT_EMPLOYEE_SQL)
			.param("id", id)
			.param("username", role.name().toLowerCase() + "-" + id)
			.param("role", role.name())
			.update();
		return id;
	}

	/** Cria um serviço do catálogo com o id informado e um nome aleatório. */
	public static void insertRepairJob(JdbcClient jdbcClient, UUID id) {
		jdbcClient.sql(INSERT_REPAIR_JOB_SQL).param("id", id).param("name", "Serviço " + id).update();
	}

	/** Cria um serviço do catálogo inativo com o id informado. */
	public static void insertInactiveRepairJob(JdbcClient jdbcClient, UUID id) {
		insertRepairJob(jdbcClient, id);
		jdbcClient.sql(DEACTIVATE_REPAIR_JOB_SQL).param("id", id).update();
	}

	/** Cria uma peça controlada por unidade, com o id informado, um nome aleatório e sem estoque. */
	public static void insertInventoryItem(JdbcClient jdbcClient, UUID id) {
		insertInventoryItem(jdbcClient, id, UnitOfMeasure.UNIT);
	}

	/** Cria um item com o id e a unidade de medida informados, um nome aleatório e sem estoque. */
	public static void insertInventoryItem(JdbcClient jdbcClient, UUID id, UnitOfMeasure unitOfMeasure) {
		jdbcClient.sql(INSERT_INVENTORY_ITEM_SQL)
			.param("id", id)
			.param("name", "Peça " + id)
			.param("type", InventoryItemType.PART.name())
			.param("unitOfMeasure", unitOfMeasure.name())
			.update();
	}

	private static String randomLetters(ThreadLocalRandom random, int count) {
		StringBuilder letters = new StringBuilder();
		for (int i = 0; i < count; i++) {
			letters.append((char) ('A' + random.nextInt(26)));
		}
		return letters.toString();
	}

	private static String load(String file) {
		return SqlFiles.load(ServiceOrderTestFixtures.class, "sql/" + file);
	}

}
