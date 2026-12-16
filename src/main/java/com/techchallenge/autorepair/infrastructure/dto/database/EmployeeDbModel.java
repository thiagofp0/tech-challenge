package com.techchallenge.autorepair.infrastructure.dto.database;

import java.util.UUID;

import com.techchallenge.autorepair.core.domain.enums.EmployeeRole;

/**
 * Linha da tabela {@code app_user}, que guarda o {@code Employee} do domínio.
 */
public record EmployeeDbModel(UUID id, String username, String passwordHash, String name, EmployeeRole role,
		boolean active) {
}
