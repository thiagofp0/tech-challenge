package com.techchallenge.autorepair.infrastructure.dto.api.requestmodel;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

@Schema(description = "Credenciais do funcionário (atendente, mecânico ou administrador).")
public record TokenRequestModel(
		@Schema(description = "Login do funcionário.", example = "admin") @NotBlank String username,
		@Schema(description = "Senha do funcionário.", example = "senha-do-administrador") @NotBlank String password) {

	/** A senha não aparece em logs nem em mensagens de erro. */
	@Override
	public String toString() {
		return "TokenRequestModel[username=" + username + ", password=***]";
	}

}
