package com.techchallenge.autorepair.core.domain.commands.serviceorder;

import java.util.UUID;

import com.techchallenge.autorepair.core.domain.entities.ServiceOrder;
import com.techchallenge.autorepair.core.domain.exceptions.DomainException;
import com.techchallenge.autorepair.core.domain.valueobjects.CustomerDocument;
import com.techchallenge.autorepair.core.domain.valueobjects.LicensePlate;

/**
 * Comando "Inicializa ordem de serviço" (fluxo 1.3 do Event Storming; ADR-0017), dado pelo
 * atendente depois de identificar o cliente pelo documento (1.1) e o veículo pela placa
 * entre os veículos dele (1.2).
 * <p>
 * Valida só o que está no pedido (ADR-0019): o documento (CPF/CNPJ) e a placa chegam aqui
 * já validados pelos value objects, e as observações (o relato do cliente) são opcionais,
 * com até {@value ServiceOrder#NOTES_MAX_LENGTH} caracteres; em branco viram ausentes.
 * O cliente e o veículo estarem cadastrados, o veículo ser do cliente e não ter outra OS
 * em aberto dependem dos dados gravados e ficam na {@code ServiceOrderApplication}. O
 * funcionário que abre a OS é obrigatório e fica na primeira linha do histórico de status
 * (issue #35).
 */
public record OpenServiceOrderCommand(CustomerDocument customerDocument, LicensePlate licensePlate, String notes,
		UUID employeeId) {

	public OpenServiceOrderCommand {
		if (customerDocument == null) {
			throw new DomainException("O documento do cliente é obrigatório.");
		}
		if (licensePlate == null) {
			throw new DomainException("A placa do veículo é obrigatória.");
		}
		notes = notes == null || notes.isBlank() ? null : notes.strip();
		if (notes != null && notes.length() > ServiceOrder.NOTES_MAX_LENGTH) {
			throw new DomainException(
					"As observações da OS devem ter no máximo " + ServiceOrder.NOTES_MAX_LENGTH + " caracteres.");
		}
		ServiceOrderCommandRules.requireEmployeeId(employeeId);
	}

}
