package com.techchallenge.autorepair.infrastructure.dto.database;

import java.util.UUID;

import com.techchallenge.autorepair.core.domain.enums.DocumentType;

/** Linha da tabela {@code customer}, que guarda o {@code Customer} do domínio. */
public record CustomerDbModel(UUID id, String name, DocumentType documentType, String documentNumber, String email,
		String phone, long version) {
}
