package com.techchallenge.autorepair.infrastructure.plugin.security;

import static org.assertj.core.api.Assertions.assertThat;

import java.security.SecureRandom;
import java.util.HashSet;
import java.util.Set;

import org.junit.jupiter.api.Test;

class QuoteDecisionTokensTest {

	private final QuoteDecisionTokens tokens = new QuoteDecisionTokens(new SecureRandom());

	@Test
	void shouldGenerateA256BitTokenSafeForUrls() {
		String token = tokens.generate();

		// 32 bytes em base64url sem preenchimento
		assertThat(token).hasSize(43).matches("[A-Za-z0-9_-]+");
	}

	@Test
	void shouldGenerateADifferentTokenEachTime() {
		Set<String> generated = new HashSet<>();
		for (int i = 0; i < 100; i++) {
			generated.add(tokens.generate());
		}

		assertThat(generated).hasSize(100);
	}

	@Test
	void shouldHashTheTokenWithSha256InLowercaseHex() {
		// Vetor de teste do SHA-256 (FIPS 180-2)
		assertThat(tokens.hash("abc"))
			.isEqualTo("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad");
	}

	@Test
	void shouldNotStoreTheTokenItself() {
		String token = tokens.generate();

		assertThat(tokens.hash(token)).hasSize(64).isNotEqualTo(token).isEqualTo(tokens.hash(token));
	}

}
