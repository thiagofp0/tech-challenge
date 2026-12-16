package com.techchallenge.autorepair.core.domain.valueobjects;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;

import com.techchallenge.autorepair.core.domain.exceptions.DomainException;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

class AccessTokenTest {

	@Test
	void shouldKeepValueAndValidity() {
		AccessToken token = new AccessToken("abc", Duration.ofMinutes(30));

		assertThat(token.value()).isEqualTo("abc");
		assertThat(token.expiresIn()).isEqualTo(Duration.ofMinutes(30));
	}

	@ParameterizedTest
	@NullAndEmptySource
	@ValueSource(strings = { " " })
	void shouldNotAcceptEmptyValue(String value) {
		assertThatThrownBy(() -> new AccessToken(value, Duration.ofHours(1)))
			.isInstanceOf(DomainException.class);
	}

	@ParameterizedTest
	@ValueSource(longs = { 0, -1 })
	void shouldNotAcceptValidityThatIsNotPositive(long seconds) {
		assertThatThrownBy(() -> new AccessToken("abc", Duration.ofSeconds(seconds)))
			.isInstanceOf(DomainException.class);
	}

	@Test
	void shouldNotAcceptMissingValidity() {
		assertThatThrownBy(() -> new AccessToken("abc", null)).isInstanceOf(DomainException.class);
	}

}
