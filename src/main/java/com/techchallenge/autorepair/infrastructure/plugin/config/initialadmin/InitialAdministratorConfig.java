package com.techchallenge.autorepair.infrastructure.plugin.config.initialadmin;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.UUID;

import com.techchallenge.autorepair.core.domain.enums.UserRole;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.util.StringUtils;

/**
 * Cria o primeiro administrador na inicialização, quando ainda não existe nenhum.
 * A senha vem de variável de ambiente para não ficar versionada numa migration
 * (ver docs/modelo-de-dados.md, decisão 5). Roda depois das migrations do Flyway.
 * Os SQL ficam em src/main/resources, no mesmo pacote desta classe, na pasta sql/.
 */
@Slf4j
@Configuration
@EnableConfigurationProperties(InitialAdministratorProperties.class)
public class InitialAdministratorConfig {

	private static final String EXISTS_APP_USER_BY_ROLE_SQL = loadSql("sql/exists_app_user_by_role.sql");
	private static final String INSERT_APP_USER_SQL = loadSql("sql/insert_app_user.sql");

	@Bean
	ApplicationRunner initialAdministratorRunner(InitialAdministratorProperties properties,
			JdbcClient jdbcClient, PasswordEncoder passwordEncoder, TransactionTemplate transactionTemplate) {
		return args -> transactionTemplate.executeWithoutResult(status -> {
			boolean administratorExists = jdbcClient.sql(EXISTS_APP_USER_BY_ROLE_SQL)
				.param("role", UserRole.ADMINISTRATOR.name())
				.query(Boolean.class)
				.single();
			if (administratorExists) {
				return;
			}
			if (!StringUtils.hasText(properties.username()) || !StringUtils.hasText(properties.password())) {
				log.warn("Nenhum administrador cadastrado e ADMIN_USERNAME/ADMIN_PASSWORD não definidos: "
						+ "o administrador inicial não foi criado.");
				return;
			}
			jdbcClient.sql(INSERT_APP_USER_SQL)
				.param("id", UUID.randomUUID())
				.param("username", properties.username())
				.param("passwordHash", passwordEncoder.encode(properties.password()))
				.param("name", properties.name())
				.param("role", UserRole.ADMINISTRATOR.name())
				.update();
			log.info("Administrador inicial '{}' criado.", properties.username());
		});
	}

	private static String loadSql(String path) {
		try {
			return new ClassPathResource(path, InitialAdministratorConfig.class).getContentAsString(StandardCharsets.UTF_8);
		}
		catch (IOException e) {
			throw new UncheckedIOException("Não foi possível ler o SQL " + path, e);
		}
	}

}
