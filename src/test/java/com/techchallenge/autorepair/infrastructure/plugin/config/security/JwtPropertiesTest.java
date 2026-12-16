package com.techchallenge.autorepair.infrastructure.plugin.config.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

class JwtPropertiesTest {

	private static final String SECRET = "a".repeat(32);

	@Test
	void shouldBuildHmacSha256KeyFromSecret() {
		JwtProperties properties = new JwtProperties(SECRET, Duration.ofHours(1));

		assertThat(properties.secretKey().getAlgorithm()).isEqualTo("HmacSHA256");
		assertThat(properties.secretKey().getEncoded()).hasSize(32);
	}

	@ParameterizedTest
	@NullAndEmptySource
	@ValueSource(strings = { "curta-demais" })
	void shouldRejectMissingOrShortSecret(String secret) {
		assertThatThrownBy(() -> new JwtProperties(secret, Duration.ofHours(1)))
			.isInstanceOf(IllegalArgumentException.class)
			.hasMessageContaining("JWT_SECRET");
	}

	@Test
	void shouldRejectSecretWith31Bytes() {
		assertThatThrownBy(() -> new JwtProperties("a".repeat(31), Duration.ofHours(1)))
			.isInstanceOf(IllegalArgumentException.class);
	}

	@Test
	void shouldRejectMissingExpiration() {
		assertThatThrownBy(() -> new JwtProperties(SECRET, null))
			.isInstanceOf(IllegalArgumentException.class)
			.hasMessageContaining("JWT_EXPIRATION");
	}

	@ParameterizedTest
	@ValueSource(longs = { 0, -60 })
	void shouldRejectExpirationThatIsNotPositive(long seconds) {
		assertThatThrownBy(() -> new JwtProperties(SECRET, Duration.ofSeconds(seconds)))
			.isInstanceOf(IllegalArgumentException.class)
			.hasMessageContaining("JWT_EXPIRATION");
	}

}
