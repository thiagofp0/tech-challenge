package com.techchallenge.autorepair.core.domain.enums;

import java.util.Collections;
import java.util.EnumSet;
import java.util.Set;

/**
 * Ações de um funcionário que movem a OS pela máquina de estados (ADR-0006), cada uma com
 * os status de onde pode partir e o status a que leva. É a tabela das transições num lugar
 * só: uma ação tentada a partir de outro status é uma transição inválida (issue #33), e o
 * status resultante é a política que reage ao evento da ação (issue #34). Nenhuma API
 * define o status diretamente.
 *
 * <pre>
 * RECEIVED → IN_DIAGNOSIS → AWAITING_APPROVAL ─┬─ aprovado → IN_PROGRESS → FINISHED → DELIVERED
 *                                              └─ reprovado ───────────────→ FINISHED → DELIVERED
 * </pre>
 *
 * A decisão do orçamento pelo cliente não está aqui: ela depende da situação do orçamento
 * ({@link QuoteStatus#PENDING}), que só existe numa OS {@code AWAITING_APPROVAL}, e o
 * resultado depende da decisão (ADR-0027).
 * A descrição completa a frase "Não é possível ..." das mensagens ao usuário.
 */
public enum ServiceOrderAction {

	/**
	 * "Adiciona serviço solicitado pelo cliente à OS"; numa OS recebida, inicia o diagnóstico
	 * (ADR-0022), e numa OS em diagnóstico o status não muda.
	 */
	ADD_REQUESTED_REPAIR_JOB("adicionar um serviço solicitado pelo cliente", ServiceOrderStatus.IN_DIAGNOSIS,
			ServiceOrderStatus.RECEIVED, ServiceOrderStatus.IN_DIAGNOSIS),

	/** "Adiciona serviço não solicitado pelo cliente à OS"; numa OS recebida, inicia o diagnóstico. */
	ADD_UNREQUESTED_REPAIR_JOB("adicionar um serviço não solicitado pelo cliente", ServiceOrderStatus.IN_DIAGNOSIS,
			ServiceOrderStatus.RECEIVED, ServiceOrderStatus.IN_DIAGNOSIS),

	/** "Adiciona peça à OS"; numa OS recebida, inicia o diagnóstico. */
	ADD_INVENTORY_ITEM("adicionar uma peça/insumo", ServiceOrderStatus.IN_DIAGNOSIS, ServiceOrderStatus.RECEIVED,
			ServiceOrderStatus.IN_DIAGNOSIS),

	/** "Finaliza o diagnóstico no sistema" → {@code AWAITING_APPROVAL}, com o orçamento gerado. */
	FINISH_DIAGNOSIS("finalizar o diagnóstico", ServiceOrderStatus.AWAITING_APPROVAL,
			ServiceOrderStatus.IN_DIAGNOSIS),

	/** "Inicia serviço no sistema" → {@code IN_PROGRESS}; exige também o orçamento aprovado. */
	START_EXECUTION("iniciar a execução", ServiceOrderStatus.IN_PROGRESS, ServiceOrderStatus.AWAITING_APPROVAL),

	/** "Utiliza peça/insumo na OS", com a baixa no estoque; o status não muda (ADR-0009). */
	USE_INVENTORY_ITEM("utilizar uma peça/insumo", ServiceOrderStatus.IN_PROGRESS, ServiceOrderStatus.IN_PROGRESS),

	/** "Não utiliza peça/insumo na OS", com a liberação da reserva; o status não muda (ADR-0009). */
	RELEASE_INVENTORY_ITEM_RESERVATION("liberar a reserva de uma peça/insumo", ServiceOrderStatus.IN_PROGRESS,
			ServiceOrderStatus.IN_PROGRESS),

	/** "Finaliza o serviço no veículo" → {@code FINISHED}. */
	FINISH_EXECUTION("finalizar a execução", ServiceOrderStatus.FINISHED, ServiceOrderStatus.IN_PROGRESS),

	/** "Sinaliza que veículo foi entregue no sistema" → {@code DELIVERED}. */
	DELIVER_VEHICLE("entregar o veículo", ServiceOrderStatus.DELIVERED, ServiceOrderStatus.FINISHED);

	private final String description;

	private final ServiceOrderStatus resultingStatus;

	private final Set<ServiceOrderStatus> allowedFrom;

	ServiceOrderAction(String description, ServiceOrderStatus resultingStatus, ServiceOrderStatus first,
			ServiceOrderStatus... rest) {
		this.description = description;
		this.resultingStatus = resultingStatus;
		this.allowedFrom = Collections.unmodifiableSet(EnumSet.of(first, rest));
	}

	public String getDescription() {
		return description;
	}

	/**
	 * O status da OS depois da ação: a política "quando ... o status muda para ..." do
	 * Event Storming que reage ao evento da ação.
	 */
	public ServiceOrderStatus getResultingStatus() {
		return resultingStatus;
	}

	/** Os status de onde a ação pode partir. */
	public Set<ServiceOrderStatus> getAllowedFrom() {
		return allowedFrom;
	}

	public boolean isAllowedFrom(ServiceOrderStatus status) {
		return allowedFrom.contains(status);
	}

}
