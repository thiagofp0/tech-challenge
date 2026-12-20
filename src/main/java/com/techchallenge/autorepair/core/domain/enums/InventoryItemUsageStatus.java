package com.techchallenge.autorepair.core.domain.enums;

/**
 * Situação de uma peça/insumo na OS (ADR-0009): {@code RESERVED} foi adicionada no
 * diagnóstico e aguarda a decisão de uso; {@code USED} foi utilizada na execução (baixa no
 * estoque); {@code RELEASED} teve a reserva abdicada (não utilizada ou orçamento
 * reprovado).
 */
public enum InventoryItemUsageStatus {
	RESERVED,
	USED,
	RELEASED
}
