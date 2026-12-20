package com.techchallenge.autorepair.core.domain.enums;

/**
 * Status da ordem de serviço, na ordem do fluxo (ADR-0006):
 *
 * <pre>
 * RECEIVED → IN_DIAGNOSIS → AWAITING_APPROVAL ─┬─ aprovado → IN_PROGRESS → FINISHED → DELIVERED
 *                                              └─ reprovado ───────────────→ FINISHED → DELIVERED
 * </pre>
 *
 * O status só muda pelas políticas que reagem aos eventos do Event Storming; nenhuma API
 * o define diretamente.
 */
public enum ServiceOrderStatus {
	RECEIVED,
	IN_DIAGNOSIS,
	AWAITING_APPROVAL,
	IN_PROGRESS,
	FINISHED,
	DELIVERED;

	/**
	 * Este status vem depois de {@code other} no fluxo, ou é o próprio. No ramo do
	 * orçamento reprovado a OS pula {@link #IN_PROGRESS}, mas a ordem dos status continua
	 * a mesma.
	 */
	public boolean isAtOrAfter(ServiceOrderStatus other) {
		return compareTo(other) >= 0;
	}
}
