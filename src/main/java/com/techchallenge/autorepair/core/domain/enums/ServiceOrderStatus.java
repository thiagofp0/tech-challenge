package com.techchallenge.autorepair.core.domain.enums;

import com.techchallenge.autorepair.core.domain.exceptions.DomainException;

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
	 * O status com este nome (ex.: {@code RECEIVED}), para os filtros das consultas, que
	 * recebem o status como texto (issue #36): os comandos não carregam o enum, para nenhum
	 * deles poder definir o status da OS (ADR-0029).
	 */
	public static ServiceOrderStatus fromName(String name) {
		for (ServiceOrderStatus status : values()) {
			if (status.name().equals(name)) {
				return status;
			}
		}
		throw new DomainException("Status da OS desconhecido: " + name + ".");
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
