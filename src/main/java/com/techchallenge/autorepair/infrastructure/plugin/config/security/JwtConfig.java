package com.techchallenge.autorepair.infrastructure.plugin.config.security;

import com.techchallenge.autorepair.infrastructure.plugin.security.AuthServiceImpl;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;

/**
 * JWT emitido e validado pela própria aplicação (ADR-0008), assinado com HS256 e a chave
 * de {@link JwtProperties}.
 * <p>
 * A validação aceita só tokens assinados com essa chave em HS256, emitidos por
 * {@link AuthServiceImpl#ISSUER} e dentro da validade ({@code exp}/{@code nbf}, com a
 * tolerância padrão de 60 segundos do Spring Security).
 */
@Configuration
@EnableConfigurationProperties(JwtProperties.class)
public class JwtConfig {

	static final String ROLE_AUTHORITY_PREFIX = "ROLE_";

	@Bean
	JwtEncoder jwtEncoder(JwtProperties properties) {
		return NimbusJwtEncoder.withSecretKey(properties.secretKey()).build();
	}

	@Bean
	JwtDecoder jwtDecoder(JwtProperties properties) {
		NimbusJwtDecoder decoder = NimbusJwtDecoder.withSecretKey(properties.secretKey())
			.macAlgorithm(MacAlgorithm.HS256)
			.build();
		decoder.setJwtValidator(JwtValidators.createDefaultWithIssuer(AuthServiceImpl.ISSUER));
		return decoder;
	}

	/**
	 * Converte o token validado na autenticação do funcionário: o principal é o {@code sub}
	 * (id do funcionário) e a claim {@code role} ({@code EmployeeRole}) vira a authority
	 * {@code ROLE_<papel>}. Na fase 1 as APIs administrativas só exigem autenticação; a
	 * authority deixa pronta a autorização por papel, se for decidida depois.
	 */
	@Bean
	JwtAuthenticationConverter jwtAuthenticationConverter() {
		JwtGrantedAuthoritiesConverter authorities = new JwtGrantedAuthoritiesConverter();
		authorities.setAuthoritiesClaimName(AuthServiceImpl.ROLE_CLAIM);
		authorities.setAuthorityPrefix(ROLE_AUTHORITY_PREFIX);

		JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
		converter.setJwtGrantedAuthoritiesConverter(authorities);
		return converter;
	}

}
