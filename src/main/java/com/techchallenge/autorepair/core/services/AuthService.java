package com.techchallenge.autorepair.core.services;

import java.util.Optional;

import com.techchallenge.autorepair.core.domain.valueobjects.AccessToken;
import com.techchallenge.autorepair.core.domain.entities.Employee;

/**
 * Ponte entre o core e a infraestrutura para tudo o que é autenticação: busca do
 * funcionário, conferência da senha e emissão do token de acesso. A
 * {@code AuthApplication} decide as regras e chama este serviço para as operações
 * técnicas, sem saber como são feitas (banco, BCrypt, JWT): isso fica no
 * {@code AuthServiceImpl}, em {@code infrastructure}.
 */
public interface AuthService {

	Optional<Employee> findEmployeeByUsername(String username);

	/** Confere a senha digitada com a senha guardada do funcionário. */
	boolean passwordMatches(Employee employee, String rawPassword);

	/** Emite o token de acesso das APIs administrativas, com o id e o papel do funcionário. */
	AccessToken issueAccessToken(Employee employee);

}
