package com.techchallenge.autorepair.infrastructure.plugin.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Dados do primeiro administrador, lidos das variáveis de ambiente
 * {@code ADMIN_USERNAME}, {@code ADMIN_PASSWORD} e {@code ADMIN_NAME}.
 */
@ConfigurationProperties(prefix = "app.initial-admin")
public record InitialAdministratorProperties(String username, String password, String name) {
}
