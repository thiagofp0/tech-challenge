package com.techchallenge.autorepair.core.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Duration;
import java.util.Optional;
import java.util.UUID;

import com.techchallenge.autorepair.core.domain.commands.employee.AuthenticateEmployeeCommand;
import com.techchallenge.autorepair.core.domain.entities.Employee;
import com.techchallenge.autorepair.core.domain.enums.EmployeeRole;
import com.techchallenge.autorepair.core.domain.exceptions.InvalidCredentialsException;
import com.techchallenge.autorepair.core.domain.valueobjects.AccessToken;
import com.techchallenge.autorepair.core.services.AuthService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class AuthApplicationTest {

	private static final String USERNAME = "maria";
	private static final String PASSWORD = "s3nha-correta";

	@Mock
	private AuthService authService;

	@InjectMocks
	private AuthApplication authApplication;

	@Test
	void shouldIssueAccessTokenWhenActiveEmployeeGivesTheRightPassword() {
		Employee employee = employee(true);
		AccessToken token = new AccessToken("token", Duration.ofHours(1));
		when(authService.findEmployeeByUsername(USERNAME)).thenReturn(Optional.of(employee));
		when(authService.passwordMatches(employee, PASSWORD)).thenReturn(true);
		when(authService.issueAccessToken(employee)).thenReturn(token);

		assertThat(authApplication.authenticate(new AuthenticateEmployeeCommand(USERNAME, PASSWORD))).isEqualTo(token);
	}

	@Test
	void shouldNotAuthenticateUnknownEmployee() {
		when(authService.findEmployeeByUsername(USERNAME)).thenReturn(Optional.empty());

		assertThatThrownBy(() -> authApplication.authenticate(new AuthenticateEmployeeCommand(USERNAME, PASSWORD)))
			.isInstanceOf(InvalidCredentialsException.class)
			.hasMessage("Usuário ou senha inválidos.");
		verify(authService, never()).issueAccessToken(any());
	}

	@Test
	void shouldNotAuthenticateWithWrongPassword() {
		Employee employee = employee(true);
		when(authService.findEmployeeByUsername(USERNAME)).thenReturn(Optional.of(employee));
		when(authService.passwordMatches(employee, "senha-errada")).thenReturn(false);

		assertThatThrownBy(() -> authApplication.authenticate(new AuthenticateEmployeeCommand(USERNAME, "senha-errada")))
			.isInstanceOf(InvalidCredentialsException.class)
			.hasMessage("Usuário ou senha inválidos.");
		verify(authService, never()).issueAccessToken(any());
	}

	@Test
	void shouldNotAuthenticateInactiveEmployeeEvenWithTheRightPassword() {
		Employee employee = employee(false);
		when(authService.findEmployeeByUsername(USERNAME)).thenReturn(Optional.of(employee));
		when(authService.passwordMatches(employee, PASSWORD)).thenReturn(true);

		assertThatThrownBy(() -> authApplication.authenticate(new AuthenticateEmployeeCommand(USERNAME, PASSWORD)))
			.isInstanceOf(InvalidCredentialsException.class)
			.hasMessage("Usuário ou senha inválidos.");
		verify(authService, never()).issueAccessToken(any());
	}

	private static Employee employee(boolean active) {
		return new Employee(UUID.randomUUID(), USERNAME, "hash", "Maria", EmployeeRole.ATTENDANT, active);
	}

}
