package com.techchallenge.autorepair.infrastructure.plugin.config.database;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.testcontainers.postgresql.PostgreSQLContainer;

/**
 * PostgreSQL dos testes, na mesma imagem do docker-compose.yml. O datasource é
 * configurado pelo {@link ServiceConnection}; o Flyway aplica as migrations ao subir
 * o contexto. Requer Docker em execução.
 */
@TestConfiguration(proxyBeanMethods = false)
public class PostgresTestcontainersConfig {

	@Bean
	@ServiceConnection
	PostgreSQLContainer postgresContainer() {
		return new PostgreSQLContainer("postgres:18-alpine");
	}

}
