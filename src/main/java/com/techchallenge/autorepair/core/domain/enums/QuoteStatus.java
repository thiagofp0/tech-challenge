package com.techchallenge.autorepair.core.domain.enums;

/**
 * Situação do orçamento da OS: {@code PENDING} aguarda a decisão do cliente;
 * {@code APPROVED} e {@code REJECTED} registram a decisão (ADR-0010).
 */
public enum QuoteStatus {
	PENDING,
	APPROVED,
	REJECTED
}
