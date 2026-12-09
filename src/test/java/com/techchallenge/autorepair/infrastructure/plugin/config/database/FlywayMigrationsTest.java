package com.techchallenge.autorepair.infrastructure.plugin.config.database;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import javax.sql.DataSource;

import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.MigrationInfo;
import org.flywaydb.core.api.MigrationState;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jdbc.test.autoconfigure.DataJdbcTest;
import org.springframework.context.annotation.Import;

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
			"repair_service",
			"inventory_item",
			"app_user",
			"service_order",
			"service_order_service",
			"service_order_inventory_item",
			"quote",
			"service_order_status_history");

	@Autowired
	private Flyway flyway;

	@Autowired
	private DataSource dataSource;

	@Test
	void allMigrationsAreAppliedSuccessfully() {
		MigrationInfo[] applied = flyway.info().applied();

		assertThat(applied).isNotEmpty();
		assertThat(applied).allSatisfy(migration -> assertThat(migration.getState()).isEqualTo(MigrationState.SUCCESS));
		assertThat(flyway.info().pending()).isEmpty();
		assertThat(Arrays.stream(applied).map(migration -> migration.getVersion().getVersion()))
			.containsExactly("1", "2", "3", "4", "5", "6", "7", "8", "9", "10");
	}

	@Test
	void allTablesOfTheDataModelExist() throws SQLException {
		assertThat(publicTables()).containsAll(EXPECTED_TABLES);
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
