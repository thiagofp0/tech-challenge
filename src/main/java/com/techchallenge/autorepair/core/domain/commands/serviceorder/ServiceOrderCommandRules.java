package com.techchallenge.autorepair.core.domain.commands.serviceorder;

import java.util.UUID;
import java.util.regex.Pattern;

import com.techchallenge.autorepair.core.domain.exceptions.DomainException;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;

/**
 * Regras de entrada repetidas nos comandos da ordem de serviço, para a mesma regra ter a
 * mesma mensagem em todos eles. Só olha o valor recebido, nunca dados gravados
 * (ADR-0019). Visível apenas dentro do pacote dos comandos.
 */
@NoArgsConstructor(access = AccessLevel.PRIVATE)
final class ServiceOrderCommandRules {

	/** Quantidade de um serviço na OS quando o pedido não a informa. */
	static final int DEFAULT_REPAIR_JOB_QUANTITY = 1;

	/** Mensagem única para qualquer token de decisão fora do formato, sem dizer o que está errado. */
	static final String INVALID_DECISION_TOKEN_MESSAGE = "Link de decisão inválido.";

	/** O token de decisão gerado no e-mail: 32 bytes em base64url sem preenchimento (ADR-0026). */
	private static final Pattern DECISION_TOKEN_FORMAT = Pattern.compile("[A-Za-z0-9_-]{43}");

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

	static void requireInventoryItemId(UUID inventoryItemId) {
		if (inventoryItemId == null) {
			throw new DomainException("A peça/insumo do estoque é obrigatória.");
		}
	}

	static void requireEmployeeId(UUID employeeId) {
		if (employeeId == null) {
			throw new DomainException("O funcionário que executa o comando é obrigatório.");
		}
	}

	/**
	 * O token de decisão do orçamento, recebido no link do e-mail, tem o formato gerado. Um
	 * token fora dele nunca corresponde a um orçamento, então nem chega a ser procurado.
	 */
	static void requireDecisionToken(String decisionToken) {
		if (decisionToken == null || !DECISION_TOKEN_FORMAT.matcher(decisionToken).matches()) {
			throw new DomainException(INVALID_DECISION_TOKEN_MESSAGE);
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
