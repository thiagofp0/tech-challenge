package com.techchallenge.autorepair.infrastructure.plugin.config.database;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.testcontainers.postgresql.PostgreSQLContainer;

/**
 * PostgreSQL dos testes, na mesma imagem do docker-compose.yml. O datasource é
 * configurado pelo {@link ServiceConnection}; o Flyway aplica as migrations ao subir
 * o primeiro contexto. Requer Docker em execução.
 * <p>
 * Um só container, com um só banco, atende todos os contextos do Spring da mesma execução.
 * Por isso cada teste cria os próprios dados, com nomes, documentos e placas aleatórios, e
 * não supõe tabelas vazias.
 */
@TestConfiguration(proxyBeanMethods = false)
public class PostgresTestcontainersConfig {

	/** Cada contexto em cache mantém o próprio pool; o padrão de 100 conexões não basta para todos. */
	private static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18-alpine")
		.withCommand("postgres", "-c", "fsync=off", "-c", "max_connections=300");

	@Bean
	@ServiceConnection
	PostgreSQLContainer postgresContainer() {
		return POSTGRES;
	}

}
