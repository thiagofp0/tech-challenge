package com.techchallenge.autorepair.infrastructure.mappers;

import com.techchallenge.autorepair.core.domain.commands.employee.AuthenticateEmployeeCommand;
import com.techchallenge.autorepair.core.domain.valueobjects.AccessToken;
import com.techchallenge.autorepair.infrastructure.dto.api.requestmodel.TokenRequestModel;
import com.techchallenge.autorepair.infrastructure.dto.api.responsemodel.TokenResponseModel;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;

/**
 * Conversões do login: o corpo da requisição vira o comando do core (ADR-0017), e o
 * token de acesso do core vira o corpo da resposta.
 */
@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class AuthMapper {

	static final String BEARER = "Bearer";

	public static AuthenticateEmployeeCommand toCommand(TokenRequestModel request) {
		return new AuthenticateEmployeeCommand(request.username(), request.password());
	}

	public static TokenResponseModel toResponse(AccessToken token) {
		return new TokenResponseModel(token.value(), BEARER, token.expiresIn().toSeconds());
	}

}
