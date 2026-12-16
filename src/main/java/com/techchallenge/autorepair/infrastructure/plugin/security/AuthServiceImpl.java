package com.techchallenge.autorepair.infrastructure.plugin.security;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;

import com.techchallenge.autorepair.core.domain.valueobjects.AccessToken;
import com.techchallenge.autorepair.core.domain.entities.Employee;
import com.techchallenge.autorepair.core.repositories.EmployeeRepository;
import com.techchallenge.autorepair.core.services.AuthService;
import com.techchallenge.autorepair.infrastructure.plugin.config.security.JwtProperties;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Component;

/**
 * Operações técnicas da autenticação: o funcionário vem do {@link EmployeeRepository},
 * a senha é conferida com o {@link PasswordEncoder} da aplicação (BCrypt) e o token é
 * um JWT HS256 (ADR-0008).
 * <p>
 * Claims do token: {@code sub} = id do funcionário, {@code username}, {@code name},
 * {@code role} (o {@code EmployeeRole}), {@code iss}, {@code iat} e {@code exp}.
 */
@Component
public class AuthServiceImpl implements AuthService {

	public static final String ISSUER = "autorepair";
	public static final String USERNAME_CLAIM = "username";
	public static final String NAME_CLAIM = "name";
	public static final String ROLE_CLAIM = "role";

	private final EmployeeRepository employeeRepository;
	private final PasswordEncoder passwordEncoder;
	private final JwtEncoder jwtEncoder;
	private final Duration expiration;
	private final Clock clock;

	@Autowired
	public AuthServiceImpl(EmployeeRepository employeeRepository, PasswordEncoder passwordEncoder,
			JwtEncoder jwtEncoder, JwtProperties jwtProperties) {
		this(employeeRepository, passwordEncoder, jwtEncoder, jwtProperties, Clock.systemUTC());
	}

	AuthServiceImpl(EmployeeRepository employeeRepository, PasswordEncoder passwordEncoder, JwtEncoder jwtEncoder,
			JwtProperties jwtProperties, Clock clock) {
		this.employeeRepository = employeeRepository;
		this.passwordEncoder = passwordEncoder;
		this.jwtEncoder = jwtEncoder;
		this.expiration = jwtProperties.expiration();
		this.clock = clock;
	}

	@Override
	public Optional<Employee> findEmployeeByUsername(String username) {
		return employeeRepository.findByUsername(username);
	}

	@Override
	public boolean passwordMatches(Employee employee, String rawPassword) {
		return passwordEncoder.matches(rawPassword, employee.getPasswordHash());
	}

	@Override
	public AccessToken issueAccessToken(Employee employee) {
		Instant issuedAt = clock.instant();
		JwtClaimsSet claims = JwtClaimsSet.builder()
			.issuer(ISSUER)
			.subject(employee.getId().toString())
			.issuedAt(issuedAt)
			.expiresAt(issuedAt.plus(expiration))
			.claim(USERNAME_CLAIM, employee.getUsername())
			.claim(NAME_CLAIM, employee.getName())
			.claim(ROLE_CLAIM, employee.getRole().name())
			.build();
		JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
		String token = jwtEncoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
		return new AccessToken(token, expiration);
	}

}
