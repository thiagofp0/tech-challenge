package com.techchallenge.autorepair.infrastructure.dto.database;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

import com.techchallenge.autorepair.core.domain.enums.QuoteStatus;

/**
 * Linha da tabela {@code quote}, que guarda o {@code Quote} do domínio. O total gravado
 * ({@code total_amount}) não é lido: o domínio o calcula a partir dos dois totais. Os
 * valores estão em reais: a moeda ainda não é persistida (ADR-0015).
 */
public record QuoteDbModel(UUID serviceOrderId, BigDecimal servicesTotal, BigDecimal partsTotal,
		QuoteStatus status, OffsetDateTime generatedAt, OffsetDateTime decidedAt) {
}
