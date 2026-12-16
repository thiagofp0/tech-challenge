package com.techchallenge.autorepair.infrastructure.plugin.config.security;

import java.nio.charset.StandardCharsets;
import java.time.Duration;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Chave de assinatura (HMAC HS256) e validade do JWT das APIs administrativas
 * (ADR-0008), lidas de {@code JWT_SECRET} e {@code JWT_EXPIRATION}.
 * <p>
 * É validada na inicialização: sem chave, ou com menos de 32 bytes (mínimo do HS256),
 * a aplicação não sobe, em vez de emitir tokens com uma chave fraca.
 */
@ConfigurationProperties(prefix = "app.security.jwt")
public record JwtProperties(String secret, Duration expiration) {

	static final int MIN_SECRET_BYTES = 32;
	static final String ALGORITHM = "HmacSHA256";

	public JwtProperties {
		if (secret == null || secret.getBytes(StandardCharsets.UTF_8).length < MIN_SECRET_BYTES) {
			throw new IllegalArgumentException("JWT_SECRET deve ser definida com pelo menos " + MIN_SECRET_BYTES
					+ " bytes (gere com: openssl rand -base64 32). Veja o .env.example.");
		}
		if (expiration == null || expiration.isNegative() || expiration.isZero()) {
			throw new IllegalArgumentException("JWT_EXPIRATION deve ser uma duração positiva, como 1h ou 30m.");
		}
	}

	public SecretKey secretKey() {
		return new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), ALGORITHM);
	}

}
