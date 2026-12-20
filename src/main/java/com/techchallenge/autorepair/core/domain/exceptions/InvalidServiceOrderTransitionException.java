package com.techchallenge.autorepair.core.domain.exceptions;

import com.techchallenge.autorepair.core.domain.enums.ServiceOrderAction;
import com.techchallenge.autorepair.core.domain.enums.ServiceOrderStatus;

/**
 * Tentativa de mover a OS fora da máquina de estados (issue #33): a ação não pode partir
 * do status atual. A mensagem diz a ação tentada e o status atual, seguidos de uma dica do
 * que falta ou do que já aconteceu, ex.: "Não é possível finalizar o diagnóstico: a OS
 * está com status "Recebida". Adicione um serviço ou uma peça antes."
 * <p>
 * É uma regra de negócio violada (422, ADR-0011); a API devolve também o status e a ação
 * em campos próprios, para o cliente da API não depender do texto.
 */
public class InvalidServiceOrderTransitionException extends DomainException {

	private final ServiceOrderStatus currentStatus;

	private final ServiceOrderAction attemptedAction;

	public InvalidServiceOrderTransitionException(ServiceOrderStatus currentStatus,
			ServiceOrderAction attemptedAction, String hint) {
		super(message(currentStatus, attemptedAction, hint));
		this.currentStatus = currentStatus;
		this.attemptedAction = attemptedAction;
	}

	public ServiceOrderStatus getCurrentStatus() {
		return currentStatus;
	}

	public ServiceOrderAction getAttemptedAction() {
		return attemptedAction;
	}

	private static String message(ServiceOrderStatus currentStatus, ServiceOrderAction attemptedAction,
			String hint) {
		return "Não é possível " + attemptedAction.getDescription() + ": a OS está com status \""
				+ currentStatus.getDescription() + "\". " + hint;
	}

}
