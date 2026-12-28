package com.techchallenge.autorepair.core.domain.rules;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import com.techchallenge.autorepair.core.domain.base.events.DomainEvent;
import com.techchallenge.autorepair.core.domain.entities.Quote;
import com.techchallenge.autorepair.core.domain.entities.ServiceOrder;
import com.techchallenge.autorepair.core.domain.entities.ServiceOrderInventoryItem;
import com.techchallenge.autorepair.core.domain.entities.ServiceOrderStatusChange;
import com.techchallenge.autorepair.core.domain.enums.ServiceOrderAction;
import com.techchallenge.autorepair.core.domain.enums.ServiceOrderStatus;
import com.techchallenge.autorepair.core.domain.events.ServiceOrderStatusChanged;
import com.techchallenge.autorepair.core.domain.exceptions.InvalidServiceOrderTransitionException;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;

/**
 * As transições de status da OS, comuns às Applications de cada fase (ADR-0033): recusa a
 * ação que não pode partir do status atual, pela tabela {@link ServiceOrderAction} (ADR-0006),
 * e monta a OS no estado novo, com o histórico e os eventos da mudança de status. São funções
 * puras: não buscam nem gravam nada.
 */
@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class ServiceOrderTransitionRules {

	// Dicas que completam a mensagem de transição inválida (InvalidServiceOrderTransitionException)
	static final String ITEMS_ONLY_UNTIL_DIAGNOSIS_FINISHED_HINT = "Serviços e peças só podem ser adicionados "
			+ "até o fim do diagnóstico, que gera o orçamento.";
	static final String DIAGNOSIS_NOT_STARTED_HINT = "O diagnóstico ainda não foi iniciado: adicione um serviço "
			+ "ou uma peça antes.";
	static final String DIAGNOSIS_ALREADY_FINISHED_HINT = "O diagnóstico já foi finalizado.";
	static final String DIAGNOSIS_NOT_FINISHED_HINT = "O diagnóstico ainda não foi finalizado.";
	static final String EXECUTION_ALREADY_STARTED_HINT = "A execução já foi iniciada.";
	static final String EXECUTION_NOT_STARTED_HINT = "A execução ainda não foi iniciada.";
	static final String SERVICE_ORDER_ALREADY_FINISHED_HINT = "A OS já foi finalizada.";
	static final String SERVICE_ORDER_NOT_FINISHED_HINT = "O veículo só pode ser entregue depois de a OS ser "
			+ "finalizada.";
	static final String VEHICLE_ALREADY_DELIVERED_HINT = "O veículo já foi entregue.";

	/**
	 * Recusa a ação que não pode partir do status atual da OS ({@link ServiceOrderAction}):
	 * a exceção diz a ação tentada e o status, com a dica do que falta ou do que já
	 * aconteceu (issue #33).
	 */
	public static void requireAllowed(ServiceOrder order, ServiceOrderAction action) {
		ServiceOrderStatus status = order.getStatus();
		if (!action.isAllowedFrom(status)) {
			throw new InvalidServiceOrderTransitionException(status, action, hintFor(action, status));
		}
	}

	/** Dica da transição inválida: o que ainda falta para a ação, ou o que já passou dela. */
	private static String hintFor(ServiceOrderAction action, ServiceOrderStatus status) {
		return switch (action) {
			// "Itens da OS Somente no Diagnóstico": depois dele, o orçamento já foi gerado com os itens da OS
			case ADD_REQUESTED_REPAIR_JOB, ADD_UNREQUESTED_REPAIR_JOB, ADD_INVENTORY_ITEM ->
				ITEMS_ONLY_UNTIL_DIAGNOSIS_FINISHED_HINT;
			case FINISH_DIAGNOSIS -> status == ServiceOrderStatus.RECEIVED ? DIAGNOSIS_NOT_STARTED_HINT
					: DIAGNOSIS_ALREADY_FINISHED_HINT;
			case START_EXECUTION -> {
				if (status.isAtOrAfter(ServiceOrderStatus.FINISHED)) {
					yield SERVICE_ORDER_ALREADY_FINISHED_HINT;
				}
				yield status == ServiceOrderStatus.IN_PROGRESS ? EXECUTION_ALREADY_STARTED_HINT
						: DIAGNOSIS_NOT_FINISHED_HINT;
			}
			case USE_INVENTORY_ITEM, RELEASE_INVENTORY_ITEM_RESERVATION, FINISH_EXECUTION ->
				status.isAtOrAfter(ServiceOrderStatus.FINISHED) ? SERVICE_ORDER_ALREADY_FINISHED_HINT
						: EXECUTION_NOT_STARTED_HINT;
			case DELIVER_VEHICLE -> status == ServiceOrderStatus.DELIVERED ? VEHICLE_ALREADY_DELIVERED_HINT
					: SERVICE_ORDER_NOT_FINISHED_HINT;
		};
	}

	/**
	 * A OS depois do diagnóstico, no status novo e com as datas da execução, da finalização
	 * e da entrega; o diagnóstico e os serviços não mudam. O construtor valida o estado
	 * novo inteiro.
	 */
	public static ServiceOrder nextState(ServiceOrder order, ServiceOrderStatus status,
			List<ServiceOrderInventoryItem> inventoryItems, Quote quote, Instant executionStartedAt,
			Instant executionFinishedAt, Instant finishedAt, Instant deliveredAt, Instant changedAt, UUID changedBy) {
		return new ServiceOrder(order.getId(), order.getCustomerId(), order.getVehicleId(), order.getMechanicId(),
				status, order.getNotes(), order.getOpenedAt(), order.getDiagnosisStartedAt(),
				order.getDiagnosisFinishedAt(), executionStartedAt, executionFinishedAt, finishedAt, deliveredAt,
				order.getRepairJobs(), inventoryItems, quote, historyWith(order, status, changedAt, changedBy),
				order.getVersion());
	}

	/**
	 * O histórico de status da OS depois do comando (issue #35): com a transição do status
	 * atual para o novo, feita agora por {@code changedBy} (nulo quando vem do cliente). Se o
	 * comando não muda o status (aprovação do orçamento, item numa OS já em diagnóstico),
	 * o histórico não muda.
	 */
	public static List<ServiceOrderStatusChange> historyWith(ServiceOrder order, ServiceOrderStatus status,
			Instant changedAt, UUID changedBy) {
		if (status == order.getStatus()) {
			return order.getStatusHistory();
		}
		List<ServiceOrderStatusChange> history = new ArrayList<>(order.getStatusHistory());
		history.add(new ServiceOrderStatusChange(UUID.randomUUID(), order.getStatus(), status, changedAt, changedBy));
		return history;
	}

	/**
	 * Os eventos "Status da OS alterado" das transições que o comando acrescentou ao
	 * histórico (ADR-0030): as mudanças de {@code after} além das que {@code before} já
	 * tinha; todas, na abertura ({@code before} nulo).
	 */
	public static List<DomainEvent> statusChanges(ServiceOrder before, ServiceOrder after) {
		int known = before == null ? 0 : before.getStatusHistory().size();
		return after.getStatusHistory()
			.stream()
			.skip(known)
			.<DomainEvent>map(change -> new ServiceOrderStatusChanged(after.getId(), change.getFromStatus(),
					change.getToStatus(), change.getChangedBy(), change.getChangedAt()))
			.toList();
	}

}
