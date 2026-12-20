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
 * o define diretamente; quais ações partem de cada status está em {@link ServiceOrderAction}.
 * A descrição é o nome do status na linguagem ubíqua, usado nas mensagens ao usuário.
 */
public enum ServiceOrderStatus {
	RECEIVED("Recebida"),
	IN_DIAGNOSIS("Em diagnóstico"),
	AWAITING_APPROVAL("Aguardando aprovação"),
	IN_PROGRESS("Em execução"),
	FINISHED("Finalizada"),
	DELIVERED("Entregue");

	private final String description;

	ServiceOrderStatus(String description) {
		this.description = description;
	}

	public String getDescription() {
		return description;
	}

	/**
	 * Este status vem depois de {@code other} no fluxo, ou é o próprio. No ramo do
	 * orçamento reprovado a OS pula {@link #IN_PROGRESS}, mas a ordem dos status continua
	 * a mesma.
	 */
	public boolean isAtOrAfter(ServiceOrderStatus other) {
		return compareTo(other) >= 0;
	}
}
