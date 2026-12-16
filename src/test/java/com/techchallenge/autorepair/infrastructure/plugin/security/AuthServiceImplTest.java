package com.techchallenge.autorepair.infrastructure.plugin.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;

import com.techchallenge.autorepair.core.domain.enums.EmployeeRole;
import com.techchallenge.autorepair.core.domain.valueobjects.AccessToken;
import com.techchallenge.autorepair.core.domain.entities.Employee;
import com.techchallenge.autorepair.core.repositories.EmployeeRepository;
import com.techchallenge.autorepair.infrastructure.plugin.config.security.JwtProperties;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.jwt.JwtTimestampValidator;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;

class AuthServiceImplTest {

	private static final JwtProperties PROPERTIES = new JwtProperties("chave-de-teste-do-emissor-com-32-bytes",
			Duration.ofMinutes(30));
	private static final Instant NOW = Instant.parse("2026-12-15T12:00:00Z");
	private static final BCryptPasswordEncoder PASSWORD_ENCODER = new BCryptPasswordEncoder(4);

	private final EmployeeRepository employeeRepository = mock(EmployeeRepository.class);

	private final AuthServiceImpl authService = new AuthServiceImpl(employeeRepository, PASSWORD_ENCODER,
			NimbusJwtEncoder.withSecretKey(PROPERTIES.secretKey()).build(), PROPERTIES,
			Clock.fixed(NOW, ZoneOffset.UTC));

	@Test
	void shouldFindEmployeeInTheRepository() {
		Employee employee = employee("hash");
		when(employeeRepository.findByUsername("joao")).thenReturn(Optional.of(employee));

		assertThat(authService.findEmployeeByUsername("joao")).contains(employee);
		assertThat(authService.findEmployeeByUsername("outro")).isEmpty();
	}

	@Test
	void shouldMatchPasswordAgainstTheBcryptHash() {
		Employee employee = employee(PASSWORD_ENCODER.encode("s3nha"));

		assertThat(authService.passwordMatches(employee, "s3nha")).isTrue();
		assertThat(authService.passwordMatches(employee, "errada")).isFalse();
	}

	@Test
	void shouldIssueHs256TokenWithEmployeeIdAndRole() {
		Employee employee = employee("hash");

		AccessToken token = authService.issueAccessToken(employee);
		Jwt jwt = decoderAt(NOW).decode(token.value());

		assertThat(jwt.getHeaders()).containsEntry("alg", "HS256");
		assertThat(jwt.getSubject()).isEqualTo(employee.getId().toString());
		assertThat(jwt.getClaimAsString("iss")).isEqualTo(AuthServiceImpl.ISSUER);
		assertThat(jwt.getClaimAsString(AuthServiceImpl.USERNAME_CLAIM)).isEqualTo("joao");
		assertThat(jwt.getClaimAsString(AuthServiceImpl.NAME_CLAIM)).isEqualTo("João Silva");
		assertThat(jwt.getClaimAsString(AuthServiceImpl.ROLE_CLAIM)).isEqualTo("MECHANIC");
		assertThat(jwt.getIssuedAt()).isEqualTo(NOW);
		assertThat(jwt.getExpiresAt()).isEqualTo(NOW.plus(Duration.ofMinutes(30)));
		assertThat(token.expiresIn()).isEqualTo(Duration.ofMinutes(30));
	}

	@Test
	void shouldIssueTokenThatOtherKeysCannotValidate() {
		JwtProperties otherKey = new JwtProperties("outra-chave-qualquer-com-mais-de-32-bytes", Duration.ofHours(1));
		NimbusJwtDecoder decoder = NimbusJwtDecoder.withSecretKey(otherKey.secretKey())
			.macAlgorithm(MacAlgorithm.HS256)
			.build();

		String token = authService.issueAccessToken(employee("hash")).value();

		assertThatThrownBy(() -> decoder.decode(token)).isInstanceOf(JwtException.class);
	}

	private static Employee employee(String passwordHash) {
		return new Employee(UUID.randomUUID(), "joao", passwordHash, "João Silva", EmployeeRole.MECHANIC, true);
	}

	/** Decoder com o relógio no instante da emissão, para o token não ser tratado como expirado. */
	private static NimbusJwtDecoder decoderAt(Instant instant) {
		NimbusJwtDecoder decoder = NimbusJwtDecoder.withSecretKey(PROPERTIES.secretKey())
			.macAlgorithm(MacAlgorithm.HS256)
			.build();
		JwtTimestampValidator timestamps = new JwtTimestampValidator();
		timestamps.setClock(Clock.fixed(instant, ZoneOffset.UTC));
		decoder.setJwtValidator(timestamps);
		return decoder;
	}

}
