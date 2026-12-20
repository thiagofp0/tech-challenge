package com.techchallenge.autorepair.infrastructure.plugin.config.database;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

import javax.sql.DataSource;

import com.techchallenge.autorepair.core.domain.valueobjects.Money;
import com.techchallenge.autorepair.infrastructure.plugin.repositories.SqlFiles;
import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.MigrationInfo;
import org.flywaydb.core.api.MigrationState;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jdbc.test.autoconfigure.DataJdbcTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.simple.JdbcClient;

/**
 * Aplica as migrations num PostgreSQL real e confere que todas rodaram e que as
 * tabelas do modelo (docs/modelo-de-dados.md) existem.
 */
@DataJdbcTest
@Import(PostgresTestcontainersConfig.class)
class FlywayMigrationsTest {

	private static final List<String> EXPECTED_TABLES = List.of(
			"customer",
			"vehicle",
			"repair_job",
			"inventory_item",
			"app_user",
			"service_order",
			"service_order_service",
			"service_order_inventory_item",
			"quote",
			"service_order_status_history");

	private static final String INSERT_INVENTORY_ITEM_SQL = SqlFiles.load(FlywayMigrationsTest.class,
			"sql/insert_inventory_item.sql");

	private static final String INSERT_REPAIR_JOB_SQL = SqlFiles.load(FlywayMigrationsTest.class,
			"sql/insert_repair_job.sql");

	private static final List<String[]> MONEY_COLUMNS = List.of(
			new String[] { "repair_job", "price" },
			new String[] { "inventory_item", "unit_price" },
			new String[] { "service_order_service", "unit_price" },
			new String[] { "service_order_inventory_item", "unit_price" },
			new String[] { "quote", "services_total" },
			new String[] { "quote", "parts_total" },
			new String[] { "quote", "total_amount" });

	@Autowired
	private Flyway flyway;

	@Autowired
	private DataSource dataSource;

	@Autowired
	private JdbcClient jdbcClient;

	@Test
	void allMigrationsAreAppliedSuccessfully() {
		MigrationInfo[] applied = flyway.info().applied();

		assertThat(applied).isNotEmpty();
		assertThat(applied).allSatisfy(migration -> assertThat(migration.getState()).isEqualTo(MigrationState.SUCCESS));
		assertThat(flyway.info().pending()).isEmpty();
		assertThat(Arrays.stream(applied).map(migration -> migration.getVersion().getVersion()))
			.containsExactly("1", "2", "3", "4", "5", "6", "7", "8", "9", "10", "11", "12", "13", "14", "15");
	}

	@Test
	void inventoryItemNameIsUniqueIgnoringCase() {
		insertInventoryItem("Filtro de Óleo");

		assertThatThrownBy(() -> insertInventoryItem("FILTRO DE ÓLEO")).isInstanceOf(DuplicateKeyException.class)
			.hasMessageContaining("uq_inventory_item_name");
	}

	@Test
	void repairJobNameIsUniqueIgnoringCase() {
		insertRepairJob("Troca de Óleo");

		assertThatThrownBy(() -> insertRepairJob("TROCA DE ÓLEO")).isInstanceOf(DuplicateKeyException.class)
			.hasMessageContaining("uq_repair_job_name");
	}

	@Test
	void serviceOrderReferencesTheRepairJobById() throws SQLException {
		try (Connection connection = dataSource.getConnection();
				ResultSet resultSet = connection.getMetaData().getImportedKeys(null, "public", "service_order_service")) {
			List<String> references = new ArrayList<>();
			while (resultSet.next()) {
				references.add(resultSet.getString("FKCOLUMN_NAME") + " -> " + resultSet.getString("PKTABLE_NAME"));
			}
			assertThat(references).contains("repair_job_id -> repair_job");
		}
	}

	@Test
	void customerPhoneIsRequired() throws SQLException {
		try (Connection connection = dataSource.getConnection();
				ResultSet resultSet = connection.getMetaData().getColumns(null, "public", "customer", "phone")) {
			assertThat(resultSet.next()).isTrue();
			assertThat(resultSet.getString("IS_NULLABLE")).isEqualTo("NO");
		}
	}

	@Test
	void allTablesOfTheDataModelExist() throws SQLException {
		assertThat(publicTables()).containsAll(EXPECTED_TABLES);
	}

	@Test
	void moneyColumnsHaveTheScaleOfMoney() throws SQLException {
		for (String[] column : MONEY_COLUMNS) {
			try (Connection connection = dataSource.getConnection();
					ResultSet resultSet = connection.getMetaData().getColumns(null, "public", column[0], column[1])) {
				assertThat(resultSet.next()).as("%s.%s existe", column[0], column[1]).isTrue();
				assertThat(resultSet.getInt("COLUMN_SIZE")).as("precisão de %s.%s", column[0], column[1]).isEqualTo(10);
				assertThat(resultSet.getInt("DECIMAL_DIGITS")).as("escala de %s.%s", column[0], column[1])
					.isEqualTo(Money.SCALE);
			}
		}
	}

	private void insertRepairJob(String name) {
		jdbcClient.sql(INSERT_REPAIR_JOB_SQL).param("id", UUID.randomUUID()).param("name", name).update();
	}

	private void insertInventoryItem(String name) {
		jdbcClient.sql(INSERT_INVENTORY_ITEM_SQL).param("id", UUID.randomUUID()).param("name", name).update();
	}

	private List<String> publicTables() throws SQLException {
		List<String> tables = new ArrayList<>();
		try (Connection connection = dataSource.getConnection();
				ResultSet resultSet = connection.getMetaData()
					.getTables(null, "public", "%", new String[] { "TABLE" })) {
			while (resultSet.next()) {
				tables.add(resultSet.getString("TABLE_NAME"));
			}
		}
		return tables;
	}

}
