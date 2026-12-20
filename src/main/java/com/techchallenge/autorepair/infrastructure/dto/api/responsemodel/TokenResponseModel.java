package com.techchallenge.autorepair.infrastructure.dto.api.responsemodel;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Resposta do login, com os nomes de campo no estilo OAuth2 (RFC 6749, seção 5.1).
 */
@Schema(description = "Token de acesso para as APIs administrativas.")
public record TokenResponseModel(
		@Schema(description = "JWT a enviar no cabeçalho Authorization: Bearer <token>.")
		@JsonProperty("access_token") String accessToken,
		@Schema(description = "Tipo do token.", example = "Bearer")
		@JsonProperty("token_type") String tokenType,
		@Schema(description = "Validade do token, em segundos, a partir da emissão.", example = "3600")
		@JsonProperty("expires_in") long expiresIn) {
}
