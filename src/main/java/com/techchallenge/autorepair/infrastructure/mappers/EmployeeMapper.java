package com.techchallenge.autorepair.infrastructure.mappers;

import com.techchallenge.autorepair.core.domain.entities.Employee;
import com.techchallenge.autorepair.infrastructure.dto.database.EmployeeDbModel;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;

/**
 * Converte a linha de {@code app_user} no {@link Employee} do domínio, que valida os
 * dados ao ser construído.
 */
@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class EmployeeMapper {

	public static Employee toDomain(EmployeeDbModel row) {
		return new Employee(row.id(), row.username(), row.passwordHash(), row.name(), row.role(), row.active());
	}

}
