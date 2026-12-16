package com.techchallenge.autorepair.infrastructure.plugin.repositories;

import java.math.BigDecimal;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

import com.techchallenge.autorepair.core.domain.enums.DocumentType;
import org.springframework.jdbc.core.simple.JdbcClient;

/**
 * Monta no banco uma OS com uma peça/insumo ou com um serviço do catálogo, para os testes
 * que dependem de "o item aparece em alguma OS" (ADR-0009) ou "o serviço aparece em
 * alguma OS" (issue #20). Enquanto o agregado {@code ServiceOrder} não existe
 * (issue #24), as linhas são inseridas direto, com documento e placa aleatórios para não
 * colidir com outros testes no banco compartilhado.
 */
public final class ServiceOrderTestFixtures {

	/** Status e situação do item ainda sem enum no domínio (issues #24, #28 e #42). */
	private static final String RECEIVED = "RECEIVED";
	private static final String RESERVED = "RESERVED";

	private static final String INSERT_CUSTOMER_SQL = load("insert_customer.sql");
	private static final String INSERT_VEHICLE_SQL = load("insert_vehicle.sql");
	private static final String INSERT_SERVICE_ORDER_SQL = load("insert_service_order.sql");
	private static final String INSERT_SERVICE_ORDER_INVENTORY_ITEM_SQL = load(
			"insert_service_order_inventory_item.sql");
	private static final String INSERT_SERVICE_ORDER_SERVICE_SQL = load("insert_service_order_service.sql");

	private ServiceOrderTestFixtures() {
	}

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
			.param("usageStatus", RESERVED)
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

	private static UUID insertServiceOrder(JdbcClient jdbcClient) {
		ThreadLocalRandom random = ThreadLocalRandom.current();
		UUID customerId = UUID.randomUUID();
		jdbcClient.sql(INSERT_CUSTOMER_SQL)
			.param("id", customerId)
			.param("documentType", DocumentType.CPF.name())
			.param("documentNumber", String.format("%011d", random.nextLong(100_000_000_000L)))
			.update();
		UUID vehicleId = UUID.randomUUID();
		jdbcClient.sql(INSERT_VEHICLE_SQL)
			.param("id", vehicleId)
			.param("customerId", customerId)
			.param("licensePlate", randomLetters(random, 3) + String.format("%04d", random.nextInt(10_000)))
			.update();
		UUID serviceOrderId = UUID.randomUUID();
		jdbcClient.sql(INSERT_SERVICE_ORDER_SQL)
			.param("id", serviceOrderId)
			.param("customerId", customerId)
			.param("vehicleId", vehicleId)
			.param("status", RECEIVED)
			.update();
		return serviceOrderId;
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
