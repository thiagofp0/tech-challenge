package com.techchallenge.autorepair.core.domain.commands.serviceorder;

import java.util.UUID;

/**
 * Comando "Sinaliza que veículo foi entregue no sistema" (fluxo 1.9 do Event Storming;
 * ADR-0017): o atendente registra que o cliente retirou o veículo da OS finalizada, o que
 * a leva a {@code DELIVERED}, o status final.
 * <p>
 * Valida só o que está no pedido (ADR-0019): o id da OS e o funcionário que executa o
 * comando são obrigatórios. A OS estar finalizada depende dos dados gravados e fica na
 * {@code ServiceOrderApplication}. Qualquer funcionário pode registrar a entrega na fase 1;
 * ele fica registrado no histórico de status (issue #35).
 */
public record DeliverVehicleCommand(UUID serviceOrderId, UUID employeeId) {

	public DeliverVehicleCommand {
		ServiceOrderCommandRules.requireServiceOrderId(serviceOrderId);
		ServiceOrderCommandRules.requireEmployeeId(employeeId);
	}

}
