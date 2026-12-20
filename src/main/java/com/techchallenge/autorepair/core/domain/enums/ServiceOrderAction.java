package com.techchallenge.autorepair.core.domain.enums;

import java.util.Collections;
import java.util.EnumSet;
import java.util.Set;

/**
 * Ações de um funcionário que movem a OS pela máquina de estados (ADR-0006), cada uma com
 * os status de onde pode partir. É a tabela das transições num lugar só: uma ação tentada
 * a partir de outro status é uma transição inválida (issue #33).
 *
 * <pre>
 * RECEIVED → IN_DIAGNOSIS → AWAITING_APPROVAL ─┬─ aprovado → IN_PROGRESS → FINISHED → DELIVERED
 *                                              └─ reprovado ───────────────→ FINISHED → DELIVERED
 * </pre>
 *
 * A decisão do orçamento pelo cliente não está aqui: ela depende da situação do orçamento
 * ({@link QuoteStatus#PENDING}), que só existe numa OS {@code AWAITING_APPROVAL}.
 * A descrição completa a frase "Não é possível ..." das mensagens ao usuário.
 */
public enum ServiceOrderAction {

	/** "Adiciona serviço solicitado pelo cliente à OS"; numa OS recebida, inicia o diagnóstico (ADR-0022). */
	ADD_REQUESTED_REPAIR_JOB("adicionar um serviço solicitado pelo cliente", ServiceOrderStatus.RECEIVED,
			ServiceOrderStatus.IN_DIAGNOSIS),

	/** "Adiciona serviço não solicitado pelo cliente à OS"; numa OS recebida, inicia o diagnóstico. */
	ADD_UNREQUESTED_REPAIR_JOB("adicionar um serviço não solicitado pelo cliente", ServiceOrderStatus.RECEIVED,
			ServiceOrderStatus.IN_DIAGNOSIS),

	/** "Adiciona peça à OS"; numa OS recebida, inicia o diagnóstico. */
	ADD_INVENTORY_ITEM("adicionar uma peça/insumo", ServiceOrderStatus.RECEIVED, ServiceOrderStatus.IN_DIAGNOSIS),

	/** "Finaliza o diagnóstico no sistema" → {@code AWAITING_APPROVAL}. */
	FINISH_DIAGNOSIS("finalizar o diagnóstico", ServiceOrderStatus.IN_DIAGNOSIS),

	/** "Inicia serviço no sistema" → {@code IN_PROGRESS}; exige também o orçamento aprovado. */
	START_EXECUTION("iniciar a execução", ServiceOrderStatus.AWAITING_APPROVAL),

	/** "Finaliza o serviço no veículo" → {@code FINISHED}. */
	FINISH_EXECUTION("finalizar a execução", ServiceOrderStatus.IN_PROGRESS),

	/** "Sinaliza que veículo foi entregue no sistema" → {@code DELIVERED}. */
	DELIVER_VEHICLE("entregar o veículo", ServiceOrderStatus.FINISHED);

	private final String description;

	private final Set<ServiceOrderStatus> allowedFrom;

	ServiceOrderAction(String description, ServiceOrderStatus first, ServiceOrderStatus... rest) {
		this.description = description;
		this.allowedFrom = Collections.unmodifiableSet(EnumSet.of(first, rest));
	}

	public String getDescription() {
		return description;
	}

	/** Os status de onde a ação pode partir. */
	public Set<ServiceOrderStatus> getAllowedFrom() {
		return allowedFrom;
	}

	public boolean isAllowedFrom(ServiceOrderStatus status) {
		return allowedFrom.contains(status);
	}

}
