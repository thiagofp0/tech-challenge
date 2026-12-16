package com.techchallenge.autorepair.core.application;

import com.techchallenge.autorepair.core.domain.commands.employee.AuthenticateEmployeeCommand;
import com.techchallenge.autorepair.core.domain.entities.Employee;
import com.techchallenge.autorepair.core.domain.exceptions.InvalidCredentialsException;
import com.techchallenge.autorepair.core.domain.valueobjects.AccessToken;
import com.techchallenge.autorepair.core.services.AuthService;

/**
 * Autenticação do funcionário (ADR-0008): confere as regras do login e devolve o
 * token de acesso exigido nas APIs administrativas.
 * <p>
 * Recebe o comando já válido (login e senha informados, ADR-0017). Regras: o
 * funcionário precisa existir, estar ativo e a senha precisa conferir. Qualquer falha
 * dá a mesma {@link InvalidCredentialsException}, para não revelar qual delas
 * aconteceu. As operações técnicas ficam com o {@link AuthService}.
 */
public class AuthApplication {

	private final AuthService authService;

	public AuthApplication(AuthService authService) {
		this.authService = authService;
	}

	public AccessToken authenticate(AuthenticateEmployeeCommand command) {
		Employee employee = authService.findEmployeeByUsername(command.username())
			.orElseThrow(InvalidCredentialsException::new);
		// A senha é conferida mesmo para o inativo, para o tempo de resposta não denunciar o caso
		boolean passwordMatches = authService.passwordMatches(employee, command.password());
		if (!passwordMatches || !employee.isActive()) {
			throw new InvalidCredentialsException();
		}
		return authService.issueAccessToken(employee);
	}

}
