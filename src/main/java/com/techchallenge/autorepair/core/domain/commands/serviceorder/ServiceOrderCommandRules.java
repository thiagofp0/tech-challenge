package com.techchallenge.autorepair.core.domain.commands.serviceorder;

import java.util.UUID;

import com.techchallenge.autorepair.core.domain.exceptions.DomainException;

/**
 * Regras de entrada repetidas nos comandos da ordem de serviço, para a mesma regra ter a
 * mesma mensagem em todos eles. Só olha o valor recebido, nunca dados gravados
 * (ADR-0019). Visível apenas dentro do pacote dos comandos.
 */
final class ServiceOrderCommandRules {

	/** Quantidade de um serviço na OS quando o pedido não a informa. */
	static final int DEFAULT_REPAIR_JOB_QUANTITY = 1;

	private ServiceOrderCommandRules() {
	}

	static void requireServiceOrderId(UUID serviceOrderId) {
		if (serviceOrderId == null) {
			throw new DomainException("O identificador da OS é obrigatório.");
		}
	}

	static void requireRepairJobId(UUID repairJobId) {
		if (repairJobId == null) {
			throw new DomainException("O serviço do catálogo é obrigatório.");
		}
	}

	static void requireEmployeeId(UUID employeeId) {
		if (employeeId == null) {
			throw new DomainException("O funcionário que executa o comando é obrigatório.");
		}
	}

	/** Quantidade opcional: ausente vale {@value #DEFAULT_REPAIR_JOB_QUANTITY}; informada, maior que zero. */
	static int requireRepairJobQuantity(Integer quantity) {
		if (quantity == null) {
			return DEFAULT_REPAIR_JOB_QUANTITY;
		}
		if (quantity <= 0) {
			throw new DomainException("A quantidade do serviço na OS deve ser maior que zero.");
		}
		return quantity;
	}

}
