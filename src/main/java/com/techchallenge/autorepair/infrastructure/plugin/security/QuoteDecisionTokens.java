package com.techchallenge.autorepair.infrastructure.plugin.security;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;

import org.springframework.stereotype.Component;

/**
 * Tokens de decisão do orçamento (ADR-0010, ADR-0026): 256 bits aleatórios de um gerador
 * criptográfico, em base64url sem preenchimento (43 caracteres, seguros numa URL). Só o
 * hash SHA-256 em hexadecimal (64 caracteres) é gravado, como uma senha; quem recebe o
 * token de volta (issue #31) calcula o mesmo hash para achar a OS.
 */
@Component
public class QuoteDecisionTokens {

	static final int TOKEN_BYTES = 32;

	private final SecureRandom secureRandom;

	public QuoteDecisionTokens(SecureRandom secureRandom) {
		this.secureRandom = secureRandom;
	}

	/** Um token novo, para ir nos links do e-mail. */
	public String generate() {
		byte[] bytes = new byte[TOKEN_BYTES];
		secureRandom.nextBytes(bytes);
		return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
	}

	/** Hash SHA-256 do token, em hexadecimal minúsculo, como fica gravado. */
	public String hash(String token) {
		try {
			byte[] digest = MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8));
			return HexFormat.of().formatHex(digest);
		}
		catch (NoSuchAlgorithmException e) {
			// Toda JVM tem SHA-256 (exigido pela especificação do Java)
			throw new IllegalStateException(e);
		}
	}

}
