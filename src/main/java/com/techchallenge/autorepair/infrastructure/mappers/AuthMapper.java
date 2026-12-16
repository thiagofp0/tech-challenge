package com.techchallenge.autorepair.infrastructure.mappers;

import com.techchallenge.autorepair.core.domain.commands.employee.AuthenticateEmployeeCommand;
import com.techchallenge.autorepair.core.domain.valueobjects.AccessToken;
import com.techchallenge.autorepair.infrastructure.dto.api.requestmodel.TokenRequest;
import com.techchallenge.autorepair.infrastructure.dto.api.responsemodel.TokenResponse;

/**
 * Conversões do login: o corpo da requisição vira o comando do core (ADR-0017), e o
 * token de acesso do core vira o corpo da resposta.
 */
public final class AuthMapper {

	static final String BEARER = "Bearer";

	private AuthMapper() {
	}

	public static AuthenticateEmployeeCommand toCommand(TokenRequest request) {
		return new AuthenticateEmployeeCommand(request.username(), request.password());
	}

	public static TokenResponse toResponse(AccessToken token) {
		return new TokenResponse(token.value(), BEARER, token.expiresIn().toSeconds());
	}

}
