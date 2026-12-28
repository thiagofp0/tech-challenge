package com.techchallenge.autorepair.core.application;

import static com.techchallenge.autorepair.core.domain.rules.InventoryReservationRules.inSavingOrder;
import static com.techchallenge.autorepair.core.domain.rules.InventoryReservationRules.releasePendingReservations;
import static com.techchallenge.autorepair.core.domain.rules.InventoryReservationRules.reservationsReleased;
import static com.techchallenge.autorepair.core.domain.rules.InventoryReservationRules.resolved;
import static com.techchallenge.autorepair.core.domain.rules.InventoryReservationRules.withoutReservation;
import static com.techchallenge.autorepair.core.domain.rules.ServiceOrderTransitionRules.nextState;
import static com.techchallenge.autorepair.core.domain.rules.ServiceOrderTransitionRules.requireAllowed;
import static com.techchallenge.autorepair.core.domain.rules.ServiceOrderTransitionRules.statusChanges;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import com.techchallenge.autorepair.core.domain.base.events.DomainEvent;
import com.techchallenge.autorepair.core.domain.commands.serviceorder.CalculateAverageExecutionTimeCommand;
import com.techchallenge.autorepair.core.domain.commands.serviceorder.FinishExecutionCommand;
import com.techchallenge.autorepair.core.domain.commands.serviceorder.ReleaseInventoryItemReservationCommand;
import com.techchallenge.autorepair.core.domain.commands.serviceorder.StartExecutionCommand;
import com.techchallenge.autorepair.core.domain.commands.serviceorder.UseInventoryItemCommand;
import com.techchallenge.autorepair.core.domain.entities.InventoryItem;
import com.techchallenge.autorepair.core.domain.entities.Quote;
import com.techchallenge.autorepair.core.domain.entities.ServiceOrder;
import com.techchallenge.autorepair.core.domain.entities.ServiceOrderInventoryItem;
import com.techchallenge.autorepair.core.domain.enums.InventoryItemUsageStatus;
import com.techchallenge.autorepair.core.domain.enums.QuoteStatus;
import com.techchallenge.autorepair.core.domain.enums.ServiceOrderAction;
import com.techchallenge.autorepair.core.domain.enums.UnitOfMeasure;
import com.techchallenge.autorepair.core.domain.events.ExecutionFinished;
import com.techchallenge.autorepair.core.domain.events.ExecutionStarted;
import com.techchallenge.autorepair.core.domain.events.InventoryItemReservationReleased;
import com.techchallenge.autorepair.core.domain.events.InventoryItemStockDeducted;
import com.techchallenge.autorepair.core.domain.events.InventoryItemUsed;
import com.techchallenge.autorepair.core.domain.exceptions.DomainException;
import com.techchallenge.autorepair.core.domain.exceptions.InvalidServiceOrderTransitionException;
import com.techchallenge.autorepair.core.domain.exceptions.NotFoundException;
import com.techchallenge.autorepair.core.domain.results.AverageExecutionTimeResult;
import com.techchallenge.autorepair.core.domain.results.FinishExecutionResult;
import com.techchallenge.autorepair.core.domain.rules.ServiceOrderTransitionRules;
import com.techchallenge.autorepair.core.domain.valueobjects.Quantity;
import com.techchallenge.autorepair.core.services.DomainEventService;
import com.techchallenge.autorepair.core.services.InventoryItemService;
import com.techchallenge.autorepair.core.services.ServiceOrderService;
import com.techchallenge.autorepair.core.services.TransactionService;
import lombok.RequiredArgsConstructor;

/**
 * Casos de uso da execução da OS (fluxos 1.7 e 3.1 do Event Storming, ADR-0032): o início e o
 * fim da execução, durante ela o uso ou não de cada peça/insumo reservada, e o tempo médio
 * de execução.
 * <p>
 * Recebe os comandos já válidos (ADR-0017) e confere as regras que dependem dos dados
 * gravados. As transições de status seguem a tabela única da máquina de estados
 * ({@link ServiceOrderTransitionRules}), e a OS e o estoque são gravados na mesma transação
 * (ADR-0024).
 */
@RequiredArgsConstructor
public class ExecutionApplication {

	static final String INVENTORY_ITEM_NOT_ON_ORDER_MESSAGE = "A peça/insumo não está nesta OS.";
	static final String INVENTORY_ITEM_ALREADY_USED_MESSAGE = "A peça/insumo já foi utilizada nesta OS.";
	static final String RESERVATION_ALREADY_RELEASED_MESSAGE = "A reserva da peça/insumo já foi liberada nesta OS.";
	static final String QUOTE_NOT_APPROVED_HINT = "O orçamento ainda não foi aprovado pelo cliente.";

	private final ServiceOrderService serviceOrderService;
	private final InventoryItemService inventoryItemService;
	private final TransactionService transactionService;
	private final DomainEventService domainEventService;
	private final Clock clock;

	/**
	 * "Inicia serviço no sistema" (fluxo 1.7) → evento "Serviço iniciado no sistema" →
	 * política "Quando o serviço é iniciado no sistema o status da OS é mudado para Em
	 * Execução". Só uma OS aguardando com o orçamento aprovado pelo cliente pode começar a
	 * execução; antes disso, ou depois de ela começar, o comando é recusado. Registra o
	 * início da execução, que com o fim alimenta o tempo médio de execução. As peças/insumos
	 * continuam reservados até o mecânico usá-los ou não (ADR-0009). O mecânico responsável
	 * não muda: qualquer funcionário pode iniciar na fase 1.
	 */
	public ServiceOrder startExecution(StartExecutionCommand command) {
		ServiceOrder order = findExisting(command.serviceOrderId());
		requireAllowed(order, ServiceOrderAction.START_EXECUTION);
		Quote quote = order.getQuote().orElseThrow();
		if (quote.getStatus() != QuoteStatus.APPROVED) {
			throw new InvalidServiceOrderTransitionException(order.getStatus(), ServiceOrderAction.START_EXECUTION,
					QUOTE_NOT_APPROVED_HINT);
		}
		Instant now = clock.instant();
		ServiceOrder started = serviceOrderService.save(nextState(order,
				ServiceOrderAction.START_EXECUTION.getResultingStatus(), order.getInventoryItems(), quote, now, null,
				null, null, now, command.employeeId()));
		List<DomainEvent> events = new ArrayList<>();
		events.add(new ExecutionStarted(order.getId(), command.employeeId(), now));
		events.addAll(statusChanges(order, started));
		domainEventService.publish(events);
		return started;
	}

	/**
	 * "Utiliza peça/insumo na OS" (fluxo 3.1) → evento "Utilizou peça/insumo em OS" →
	 * política "Quando uma peça/insumo é utilizada em uma OS, diminui-se a quantidade
	 * utilizada do item no estoque". Só numa OS em execução, e só para uma linha ainda
	 * reservada: cada peça/insumo da OS é resolvida uma única vez (ADR-0009).
	 * <p>
	 * A linha vira {@code USED} com a quantidade de fato usada, no máximo a reservada (o
	 * construtor da linha recusa mais que isso). No estoque, a quantidade em mãos diminui o
	 * que foi usado e a reservada diminui a reserva inteira da linha: a sobra, se houver,
	 * volta ao disponível. O orçamento aprovado e o status da OS não mudam. Qualquer
	 * funcionário pode registrar o uso na fase 1.
	 * <p>
	 * A OS e o estoque são gravados na mesma transação (ADR-0024): um uso sem a baixa, ou o
	 * contrário, deixaria o estoque errado.
	 */
	public ServiceOrder useInventoryItem(UseInventoryItemCommand command) {
		ServiceOrder order = findExisting(command.serviceOrderId());
		requireAllowed(order, ServiceOrderAction.USE_INVENTORY_ITEM);
		ServiceOrderInventoryItem line = findReservedLine(order, command.inventoryItemId());
		InventoryItem item = findStockOf(line);
		Quantity usedQuantity = command.usedQuantity();
		if (!item.getUnitOfMeasure().accepts(usedQuantity)) {
			throw new DomainException(UnitOfMeasure.WHOLE_QUANTITIES_ONLY_MESSAGE);
		}
		Instant now = clock.instant();
		ServiceOrder withUsage = withResolvedLine(order, ServiceOrderAction.USE_INVENTORY_ITEM,
				resolved(line, InventoryItemUsageStatus.USED, usedQuantity, now), now, command.employeeId());
		ServiceOrder saved = saveWithStock(withUsage, List.of(withoutReservation(item, line, usedQuantity)));
		List<DomainEvent> events = new ArrayList<>();
		events.add(new InventoryItemUsed(order.getId(), item.getId(), usedQuantity, command.employeeId(), now));
		events.add(new InventoryItemStockDeducted(item.getId(), order.getId(), usedQuantity, now));
		Quantity leftover = line.getReservedQuantity().minus(usedQuantity);
		if (!leftover.isZero()) {
			events.add(new InventoryItemReservationReleased(order.getId(), item.getId(), leftover, now));
		}
		domainEventService.publish(events);
		return saved;
	}

	/**
	 * "Não utiliza peça/insumo na OS" (fluxo 3.1) → evento "Abdicou da reserva da
	 * peça/insumo". Só numa OS em execução, e só para uma linha ainda reservada (ADR-0009).
	 * A linha vira {@code RELEASED}, e a quantidade reservada do estoque diminui, sem mudar a
	 * quantidade em mãos: o item volta ao disponível sem esperar o fim da execução, que
	 * liberaria a reserva de qualquer forma (ADR-0028). O orçamento e o status não mudam. A OS
	 * e o estoque são gravados na mesma transação (ADR-0024).
	 */
	public ServiceOrder releaseInventoryItemReservation(ReleaseInventoryItemReservationCommand command) {
		ServiceOrder order = findExisting(command.serviceOrderId());
		requireAllowed(order, ServiceOrderAction.RELEASE_INVENTORY_ITEM_RESERVATION);
		ServiceOrderInventoryItem line = findReservedLine(order, command.inventoryItemId());
		InventoryItem released = withoutReservation(findStockOf(line), line, Quantity.zero());
		Instant now = clock.instant();
		ServiceOrder withRelease = withResolvedLine(order, ServiceOrderAction.RELEASE_INVENTORY_ITEM_RESERVATION,
				resolved(line, InventoryItemUsageStatus.RELEASED, null, now), now, command.employeeId());
		ServiceOrder saved = saveWithStock(withRelease, List.of(released));
		domainEventService.publish(List.of(new InventoryItemReservationReleased(order.getId(),
				line.getInventoryItemId(), line.getReservedQuantity(), now)));
		return saved;
	}

	/**
	 * "Finaliza o serviço no veículo" (fluxo 1.7) → evento "Serviço finalizado" → política
	 * "Quando o serviço é finalizado no sistema, o status da OS muda para Finalizada". Só
	 * uma OS em execução pode ser finalizada. O fim da execução e a finalização são o mesmo
	 * momento.
	 * <p>
	 * As peças/insumos que continuam reservados não foram usados no serviço: a reserva de
	 * cada um é liberada (ADR-0028), como na reprovação. A linha vira {@code RELEASED} e a
	 * quantidade reservada do estoque diminui, sem mudar a quantidade em mãos. A OS e o
	 * estoque são gravados na mesma transação (ADR-0024).
	 * <p>
	 * Depois da transação, os eventos "Serviço finalizado", a liberação de cada reserva e a
	 * mudança de status são publicados (ADR-0031), e a política "Quando o serviço é
	 * Finalizado, o cliente é notificado por email" avisa o cliente de que o veículo pode
	 * ser retirado (fluxo 1.9). Uma falha do provedor não desfaz a finalização (ADR-0026) e
	 * só aparece no resultado.
	 */
	public FinishExecutionResult finishExecution(FinishExecutionCommand command) {
		ServiceOrder order = findExisting(command.serviceOrderId());
		requireAllowed(order, ServiceOrderAction.FINISH_EXECUTION);
		List<InventoryItem> stockReleased = stockWithoutPendingReservations(order);
		Instant now = clock.instant();
		ServiceOrder finished = nextState(order, ServiceOrderAction.FINISH_EXECUTION.getResultingStatus(),
				releasePendingReservations(order, now), order.getQuote().orElseThrow(), order.getExecutionStartedAt(),
				now, now, null, now, command.employeeId());
		ServiceOrder saved = saveWithStock(finished, stockReleased);
		List<DomainEvent> events = new ArrayList<>();
		events.add(new ExecutionFinished(order.getId(), command.employeeId(), now));
		events.addAll(reservationsReleased(order, now));
		events.addAll(statusChanges(order, saved));
		boolean notified = domainEventService.publish(events);
		return new FinishExecutionResult(saved, notified);
	}

	/**
	 * "Tempo Médio de Execução" (requisito do desafio, issue #46): a média, por OS, do tempo
	 * corrido entre o início e o fim da execução. Entram as OS cuja execução terminou no
	 * período, já entregues ou não; as com orçamento reprovado nunca foram executadas e ficam
	 * de fora. Um período sem nenhuma OS não é um erro: o resultado vem sem média.
	 */
	public AverageExecutionTimeResult calculateAverageExecutionTime(CalculateAverageExecutionTimeCommand command) {
		return serviceOrderService.calculateAverageExecutionTime(command.period());
	}

	/** A linha desta peça/insumo na OS, que precisa ainda estar reservada: a decisão de uso é uma só. */
	private static ServiceOrderInventoryItem findReservedLine(ServiceOrder order, UUID inventoryItemId) {
		ServiceOrderInventoryItem line = order.getInventoryItems()
			.stream()
			.filter(item -> item.getInventoryItemId().equals(inventoryItemId))
			.findFirst()
			.orElseThrow(() -> new NotFoundException(INVENTORY_ITEM_NOT_ON_ORDER_MESSAGE));
		if (!line.isReserved()) {
			throw new DomainException(line.getUsageStatus() == InventoryItemUsageStatus.USED
					? INVENTORY_ITEM_ALREADY_USED_MESSAGE : RESERVATION_ALREADY_RELEASED_MESSAGE);
		}
		return line;
	}

	/** A OS em execução com esta linha de peça/insumo resolvida; as outras linhas não mudam. */
	private static ServiceOrder withResolvedLine(ServiceOrder order, ServiceOrderAction action,
			ServiceOrderInventoryItem resolvedLine, Instant now, UUID employeeId) {
		List<ServiceOrderInventoryItem> inventoryItems = order.getInventoryItems()
			.stream()
			.map(line -> line.equals(resolvedLine) ? resolvedLine : line)
			.toList();
		return nextState(order, action.getResultingStatus(), inventoryItems, order.getQuote().orElseThrow(),
				order.getExecutionStartedAt(), null, null, null, now, employeeId);
	}

	/** As peças/insumos do estoque sem as reservas pendentes desta OS; a quantidade em mãos não muda. */
	private List<InventoryItem> stockWithoutPendingReservations(ServiceOrder order) {
		return order.getInventoryItems()
			.stream()
			.filter(ServiceOrderInventoryItem::isReserved)
			.map(line -> withoutReservation(findStockOf(line), line, Quantity.zero()))
			.toList();
	}

	private InventoryItem findStockOf(ServiceOrderInventoryItem line) {
		return inventoryItemService.findInventoryItem(line.getInventoryItemId())
			.orElseThrow(() -> new NotFoundException(InventoryItemApplication.NOT_FOUND_MESSAGE));
	}

	/**
	 * Grava as peças/insumos do estoque e a OS na mesma transação (ADR-0024): uma reserva
	 * resolvida na OS e presa no estoque, ou o contrário, deixaria o estoque errado.
	 */
	private ServiceOrder saveWithStock(ServiceOrder order, List<InventoryItem> stock) {
		return transactionService.inTransaction(() -> {
			inSavingOrder(stock).forEach(inventoryItemService::save);
			return serviceOrderService.save(order);
		});
	}

	private ServiceOrder findExisting(UUID serviceOrderId) {
		return serviceOrderService.findServiceOrder(serviceOrderId)
			.orElseThrow(() -> new NotFoundException(ServiceOrderApplication.SERVICE_ORDER_NOT_FOUND_MESSAGE));
	}

}
