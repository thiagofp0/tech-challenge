package com.techchallenge.autorepair.infrastructure.controllers;

import com.techchallenge.autorepair.core.application.AuthApplication;
import com.techchallenge.autorepair.core.domain.commands.employee.AuthenticateEmployeeCommand;
import com.techchallenge.autorepair.infrastructure.dto.api.requestmodel.TokenRequestModel;
import com.techchallenge.autorepair.infrastructure.dto.api.responsemodel.TokenResponseModel;
import com.techchallenge.autorepair.infrastructure.mappers.AuthMapper;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Login do funcionário (ADR-0008): endpoint público que devolve o JWT exigido nas
 * APIs administrativas. Converte o {@link TokenRequestModel} no
 * {@link AuthenticateEmployeeCommand} antes de chamar a {@link AuthApplication}
 * (ADR-0017).
 */
@RestController
@RequestMapping("/auth")
@Tag(name = "Autenticação", description = "Login dos funcionários e emissão do token de acesso.")
public class AuthController {

	public static final String TOKEN_PATH = "/auth/token";

	private final AuthApplication authApplication;

	public AuthController(AuthApplication authApplication) {
		this.authApplication = authApplication;
	}

	@PostMapping("/token")
	@SecurityRequirements
	@Operation(summary = "Autentica o funcionário e emite o token de acesso",
			description = "Endpoint público. Devolve um JWT (HS256) com o id e o papel do funcionário, "
					+ "a ser enviado no cabeçalho Authorization: Bearer <token> das APIs administrativas.")
	@ApiResponse(responseCode = "200", description = "Funcionário autenticado.")
	@ApiResponse(responseCode = "400", description = "Login ou senha não informados.",
			content = @Content(mediaType = "application/problem+json",
					schema = @Schema(implementation = ProblemDetail.class)))
	@ApiResponse(responseCode = "401",
			description = "Usuário ou senha inválidos, ou funcionário inativo (mesma resposta nos três casos).",
			content = @Content(mediaType = "application/problem+json",
					schema = @Schema(implementation = ProblemDetail.class)))
	public TokenResponseModel issueToken(@Valid @RequestBody TokenRequestModel request) {
		// O RequestModel vira o comando do core aqui, na borda (ADR-0017)
		AuthenticateEmployeeCommand command = AuthMapper.toCommand(request);
		return AuthMapper.toResponse(authApplication.authenticate(command));
	}

}
