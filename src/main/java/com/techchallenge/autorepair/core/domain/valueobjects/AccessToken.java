package com.techchallenge.autorepair.core.domain.valueobjects;

import java.time.Duration;

import com.techchallenge.autorepair.core.domain.exceptions.DomainException;

/**
 * Token de acesso emitido para um funcionário autenticado (value object). O {@code value} é opaco
 * para o core: o formato (JWT) é decidido pela implementação do {@code AuthService}.
 *
 * @param value     o token, enviado depois no cabeçalho {@code Authorization: Bearer}
 * @param expiresIn por quanto tempo o token vale, a partir da emissão
 */
public record AccessToken(String value, Duration expiresIn) {

	public AccessToken {
		if (value == null || value.isBlank()) {
			throw new DomainException("O token de acesso não pode ser vazio.");
		}
		if (expiresIn == null || expiresIn.isNegative() || expiresIn.isZero()) {
			throw new DomainException("A validade do token de acesso deve ser positiva.");
		}
	}

}
