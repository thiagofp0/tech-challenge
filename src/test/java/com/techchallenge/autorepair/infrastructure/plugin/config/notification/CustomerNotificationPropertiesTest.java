package com.techchallenge.autorepair.infrastructure.plugin.config.notification;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.net.URI;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class CustomerNotificationPropertiesTest {

	@Test
	void shouldAcceptAnHttpUrlAndASender() {
		CustomerNotificationProperties properties = new CustomerNotificationProperties(
				URI.create("https://oficina.exemplo.com"), "oficina@exemplo.com");

		assertThat(properties.publicUrl()).hasHost("oficina.exemplo.com");
		assertThat(properties.from()).isEqualTo("oficina@exemplo.com");
	}

	@ParameterizedTest
	@ValueSource(strings = { "localhost:8080", "ftp://oficina.exemplo.com", "/quote-decisions" })
	void shouldRefuseAPublicUrlThatIsNotAFullHttpUrl(String url) {
		assertThatThrownBy(() -> new CustomerNotificationProperties(URI.create(url), "oficina@exemplo.com"))
			.isInstanceOf(IllegalArgumentException.class)
			.hasMessageContaining("APP_PUBLIC_URL");
	}

	@Test
	void shouldRequireThePublicUrlAndTheSender() {
		assertThatThrownBy(() -> new CustomerNotificationProperties(null, "oficina@exemplo.com"))
			.isInstanceOf(IllegalArgumentException.class)
			.hasMessageContaining("APP_PUBLIC_URL");
		assertThatThrownBy(() -> new CustomerNotificationProperties(URI.create("http://localhost:8080"), " "))
			.isInstanceOf(IllegalArgumentException.class)
			.hasMessageContaining("MAIL_FROM");
	}

}
