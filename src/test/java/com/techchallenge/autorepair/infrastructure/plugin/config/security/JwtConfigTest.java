package com.techchallenge.autorepair.infrastructure.plugin.config.security;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.UUID;

import com.techchallenge.autorepair.core.domain.enums.EmployeeRole;
import com.techchallenge.autorepair.infrastructure.plugin.security.AuthServiceImpl;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;

class JwtConfigTest {

	@ParameterizedTest
	@EnumSource(EmployeeRole.class)
	void shouldAuthenticateTheEmployeeBySubjectWithTheRoleAsAuthority(EmployeeRole role) {
		String employeeId = UUID.randomUUID().toString();
		Jwt jwt = Jwt.withTokenValue("token")
			.header("alg", "HS256")
			.subject(employeeId)
			.issuedAt(Instant.now())
			.claim(AuthServiceImpl.ROLE_CLAIM, role.name())
			.build();

		AbstractAuthenticationToken authentication = new JwtConfig().jwtAuthenticationConverter().convert(jwt);

		assertThat(authentication.getName()).isEqualTo(employeeId);
		assertThat(authentication.getAuthorities()).extracting(GrantedAuthority::getAuthority)
			.contains("ROLE_" + role.name());
	}

}
