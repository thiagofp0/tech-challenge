package com.techchallenge.autorepair.infrastructure.plugin.config.notification;

import java.security.SecureRandom;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Notificações ao cliente por e-mail (ADR-0026): habilita as {@link CustomerNotificationProperties}
 * e fornece o gerador aleatório criptográfico dos tokens de decisão do orçamento. O
 * {@code JavaMailSender} vem da autoconfiguração do Spring Boot, a partir de
 * {@code spring.mail.*}.
 */
@Configuration
@EnableConfigurationProperties(CustomerNotificationProperties.class)
public class NotificationConfig {

	@Bean
	SecureRandom secureRandom() {
		return new SecureRandom();
	}

}
