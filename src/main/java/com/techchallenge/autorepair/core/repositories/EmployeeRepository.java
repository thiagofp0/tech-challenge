package com.techchallenge.autorepair.core.repositories;

import java.util.Optional;

import com.techchallenge.autorepair.core.domain.entities.Employee;

/**
 * Port de persistência dos funcionários. A implementação fica em
 * {@code infrastructure/plugin/repositories}.
 */
public interface EmployeeRepository {

	Optional<Employee> findByUsername(String username);

}
