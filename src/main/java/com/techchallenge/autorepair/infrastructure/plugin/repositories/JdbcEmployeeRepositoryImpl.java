package com.techchallenge.autorepair.infrastructure.plugin.repositories;

import java.util.Optional;

import com.techchallenge.autorepair.core.repositories.EmployeeRepository;
import com.techchallenge.autorepair.core.domain.entities.Employee;
import com.techchallenge.autorepair.infrastructure.dto.database.EmployeeDbModel;
import com.techchallenge.autorepair.infrastructure.mappers.EmployeeMapper;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/**
 * Funcionários na tabela {@code app_user}. Os SQL ficam em {@code sql/}, no mesmo
 * pacote desta classe, em {@code src/main/resources}.
 */
@Repository
public class JdbcEmployeeRepositoryImpl implements EmployeeRepository {

	private static final String FIND_BY_USERNAME_SQL = SqlFiles.load(JdbcEmployeeRepositoryImpl.class,
			"sql/find_employee_by_username.sql");

	private final JdbcClient jdbcClient;

	public JdbcEmployeeRepositoryImpl(JdbcClient jdbcClient) {
		this.jdbcClient = jdbcClient;
	}

	@Override
	public Optional<Employee> findByUsername(String username) {
		return jdbcClient.sql(FIND_BY_USERNAME_SQL)
			.param("username", username)
			.query(EmployeeDbModel.class)
			.optional()
			.map(EmployeeMapper::toDomain);
	}

}
