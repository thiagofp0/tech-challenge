package com.techchallenge.autorepair.infrastructure.plugin.config.notification;

import java.net.URI;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Configuração dos e-mails ao cliente (ADR-0026). {@code publicUrl} é o endereço da API
 * como o cliente o enxerga (variável {@code APP_PUBLIC_URL}), base dos links de aprovar e
 * reprovar; {@code from} é o remetente (variável {@code MAIL_FROM}). Os dados do servidor
 * SMTP ficam em {@code spring.mail.*}.
 */
@ConfigurationProperties(prefix = "app.notification")
public record CustomerNotificationProperties(URI publicUrl, String from) {

	public CustomerNotificationProperties {
		if (publicUrl == null || publicUrl.getHost() == null
				|| !("http".equals(publicUrl.getScheme()) || "https".equals(publicUrl.getScheme()))) {
			throw new IllegalArgumentException(
					"APP_PUBLIC_URL deve ser uma URL http(s) completa, como http://localhost:8080. Veja o .env.example.");
		}
		if (from == null || from.isBlank()) {
			throw new IllegalArgumentException("MAIL_FROM deve ser o e-mail remetente. Veja o .env.example.");
		}
	}

}
