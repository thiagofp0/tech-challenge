package com.techchallenge.autorepair.infrastructure.dto.database;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Linha da tabela {@code repair_job}, que guarda o {@code RepairJob} do domínio (serviço
 * do catálogo). O preço está em reais: a moeda ainda não é persistida (ADR-0015).
 */
public record RepairJobDbModel(UUID id, String name, String description, BigDecimal price, boolean active,
		long version) {
}
