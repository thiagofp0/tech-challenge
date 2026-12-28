package com.techchallenge.autorepair.core.application;

import static com.techchallenge.autorepair.core.domain.rules.ServiceOrderTransitionRules.historyWith;
import static com.techchallenge.autorepair.core.domain.rules.ServiceOrderTransitionRules.requireAllowed;
import static com.techchallenge.autorepair.core.domain.rules.ServiceOrderTransitionRules.statusChanges;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import com.techchallenge.autorepair.core.domain.base.events.DomainEvent;
import com.techchallenge.autorepair.core.domain.commands.serviceorder.AddInventoryItemCommand;
import com.techchallenge.autorepair.core.domain.commands.serviceorder.AddRequestedRepairJobCommand;
import com.techchallenge.autorepair.core.domain.commands.serviceorder.AddUnrequestedRepairJobCommand;
import com.techchallenge.autorepair.core.domain.commands.serviceorder.FinishDiagnosisCommand;
import com.techchallenge.autorepair.core.domain.entities.InventoryItem;
import com.techchallenge.autorepair.core.domain.entities.Quote;
import com.techchallenge.autorepair.core.domain.entities.RepairJob;
import com.techchallenge.autorepair.core.domain.entities.ServiceOrder;
import com.techchallenge.autorepair.core.domain.entities.ServiceOrderInventoryItem;
import com.techchallenge.autorepair.core.domain.entities.ServiceOrderRepairJob;
import com.techchallenge.autorepair.core.domain.enums.InventoryItemUsageStatus;
import com.techchallenge.autorepair.core.domain.enums.ServiceOrderAction;
import com.techchallenge.autorepair.core.domain.enums.ServiceOrderStatus;
import com.techchallenge.autorepair.core.domain.enums.UnitOfMeasure;
import com.techchallenge.autorepair.core.domain.events.DiagnosisFinished;
import com.techchallenge.autorepair.core.domain.events.InventoryItemReserved;
import com.techchallenge.autorepair.core.domain.events.QuoteGenerated;
import com.techchallenge.autorepair.core.domain.events.RequestedRepairJobAdded;
import com.techchallenge.autorepair.core.domain.events.UnrequestedRepairJobAdded;
import com.techchallenge.autorepair.core.domain.exceptions.DomainException;
import com.techchallenge.autorepair.core.domain.exceptions.InsufficientStockException;
import com.techchallenge.autorepair.core.domain.exceptions.NotFoundException;
import com.techchallenge.autorepair.core.domain.results.FinishDiagnosisResult;
import com.techchallenge.autorepair.core.domain.rules.ServiceOrderTransitionRules;
import com.techchallenge.autorepair.core.domain.valueobjects.Quantity;
import com.techchallenge.autorepair.core.services.DomainEventService;
import com.techchallenge.autorepair.core.services.InventoryItemService;
import com.techchallenge.autorepair.core.services.RepairJobService;
import com.techchallenge.autorepair.core.services.ServiceOrderService;
import com.techchallenge.autorepair.core.services.TransactionService;

/**
 * Casos de uso do diagnóstico da OS (fluxos 1.4 e 1.5 do Event Storming, ADR-0032): a
 * inclusão dos serviços solicitados e não solicitados pelo cliente e das peças/insumos, que
 * inicia o diagnóstico (ADR-0022), e o fim do diagnóstico, que gera o orçamento.
 * <p>
 * Recebe os comandos já válidos (ADR-0017) e confere as regras que dependem dos dados
 * gravados. Serviço do catálogo e peça/insumo são outros agregados, consultados pelos
 * respectivos Services e referenciados na OS só pelo id. As transições de status seguem a
 * tabela única da máquina de estados ({@link ServiceOrderTransitionRules}).
 */
public class DiagnosisApplication {

	static final String REPAIR_JOB_NOT_FOUND_MESSAGE = "Serviço não encontrado.";
	static final String INACTIVE_REPAIR_JOB_MESSAGE = "O serviço está inativo e não pode ser adicionado a novas OS.";
	static final String REPAIR_JOB_ALREADY_ADDED_MESSAGE = "O serviço já está na OS.";

	private final ServiceOrderService serviceOrderService;
	private final RepairJobService repairJobService;
	private final InventoryItemService inventoryItemService;
	private final TransactionService transactionService;
	private final DomainEventService domainEventService;
	private final Clock clock;

	public DiagnosisApplication(ServiceOrderService serviceOrderService, RepairJobService repairJobService,
			InventoryItemService inventoryItemService, TransactionService transactionService,
			DomainEventService domainEventService, Clock clock) {
		this.serviceOrderService = serviceOrderService;
		this.repairJobService = repairJobService;
		this.inventoryItemService = inventoryItemService;
		this.transactionService = transactionService;
		this.domainEventService = domainEventService;
		this.clock = clock;
	}

	/**
	 * "Adiciona serviço solicitado pelo cliente à OS" (fluxo 1.4): um serviço do catálogo
	 * que o cliente pediu. Ver {@link #addRepairJob}.
	 */
	public ServiceOrder addRequestedRepairJob(AddRequestedRepairJobCommand command) {
		return addRepairJob(command.serviceOrderId(), command.repairJobId(), command.quantity(), true,
				command.employeeId());
	}

	/**
	 * "Adiciona serviço não solicitado pelo cliente à OS" (fluxo 1.4): um serviço do
	 * catálogo que o mecânico encontrou como necessário. Ver {@link #addRepairJob}.
	 */
	public ServiceOrder addUnrequestedRepairJob(AddUnrequestedRepairJobCommand command) {
		return addRepairJob(command.serviceOrderId(), command.repairJobId(), command.quantity(), false,
				command.employeeId());
	}

	/**
	 * Inclusão de um serviço do catálogo na OS, solicitado ou não pelo cliente. Os itens
	 * só entram até o fim do diagnóstico (a OS está recebida ou em diagnóstico); o serviço
	 * precisa estar ativo e ainda não estar na OS. A OS guarda o nome e o preço do
	 * catálogo naquele momento. Numa OS recebida, a inclusão inicia o diagnóstico
	 * ({@link #startDiagnosisOnFirstItem}).
	 */
	private ServiceOrder addRepairJob(UUID serviceOrderId, UUID repairJobId, int quantity,
			boolean requestedByCustomer, UUID employeeId) {
		ServiceOrder order = findExisting(serviceOrderId);
		ServiceOrderAction action = requestedByCustomer ? ServiceOrderAction.ADD_REQUESTED_REPAIR_JOB
				: ServiceOrderAction.ADD_UNREQUESTED_REPAIR_JOB;
		requireAllowed(order, action);
		RepairJob repairJob = repairJobService.findRepairJob(repairJobId)
			.orElseThrow(() -> new NotFoundException(REPAIR_JOB_NOT_FOUND_MESSAGE));
		if (!repairJob.isActive()) {
			throw new DomainException(INACTIVE_REPAIR_JOB_MESSAGE);
		}
		boolean alreadyAdded = order.getRepairJobs()
			.stream()
			.anyMatch(job -> job.getRepairJobId().equals(repairJob.getId()));
		if (alreadyAdded) {
			throw new DomainException(REPAIR_JOB_ALREADY_ADDED_MESSAGE);
		}
		Instant now = clock.instant();
		List<ServiceOrderRepairJob> repairJobs = new ArrayList<>(order.getRepairJobs());
		repairJobs.add(new ServiceOrderRepairJob(UUID.randomUUID(), repairJob.getId(), repairJob.getName(),
				repairJob.getPrice(), quantity, requestedByCustomer, now));
		ServiceOrder saved = serviceOrderService.save(startDiagnosisOnFirstItem(order, action, repairJobs,
				order.getInventoryItems(), employeeId, now));
		List<DomainEvent> events = new ArrayList<>();
		events.add(requestedByCustomer ? new RequestedRepairJobAdded(order.getId(), repairJob.getId(), quantity,
				employeeId, now) : new UnrequestedRepairJobAdded(order.getId(), repairJob.getId(), quantity, employeeId, now));
		events.addAll(statusChanges(order, saved));
		domainEventService.publish(events);
		return saved;
	}

	/**
	 * "Adiciona peça/insumo à OS" (fluxos 1.4 e 3.1): reserva a quantidade do item para a OS
	 * (ADR-0009). A quantidade em mãos não muda; a reservada do item aumenta, e a reserva só
	 * é feita se houver disponível suficiente; senão, nada é gravado e a
	 * {@link InsufficientStockException} diz quanto há (issue #43). Os itens só entram até
	 * o fim do diagnóstico, e numa OS recebida a inclusão inicia o diagnóstico
	 * ({@link #startDiagnosisOnFirstItem}).
	 * <p>
	 * Se o item já está na OS, a quantidade nova soma à reserva da mesma linha, que mantém
	 * a data de inclusão, o nome e o preço da primeira reserva. Senão, a linha nova copia o
	 * nome e o preço atuais do item.
	 * <p>
	 * A linha na OS e a reserva no estoque são dois agregados gravados na mesma transação
	 * (ADR-0024): uma reserva sem a linha, ou o contrário, deixaria o disponível errado. Se
	 * outra operação mudou a OS ou o item nesse meio-tempo, o lock otimista recusa a
	 * gravação e nada fica gravado.
	 */
	public ServiceOrder addInventoryItem(AddInventoryItemCommand command) {
		ServiceOrder order = findExisting(command.serviceOrderId());
		requireAllowed(order, ServiceOrderAction.ADD_INVENTORY_ITEM);
		InventoryItem item = inventoryItemService.findInventoryItem(command.inventoryItemId())
			.orElseThrow(() -> new NotFoundException(InventoryItemApplication.NOT_FOUND_MESSAGE));
		Quantity quantity = command.quantity();
		if (!item.getUnitOfMeasure().accepts(quantity)) {
			throw new DomainException(UnitOfMeasure.WHOLE_QUANTITIES_ONLY_MESSAGE);
		}
		if (item.getAvailableQuantity().isLessThan(quantity)) {
			throw new InsufficientStockException(item.getId(), item.getName(), quantity, item.getAvailableQuantity());
		}
		Instant now = clock.instant();
		List<ServiceOrderInventoryItem> inventoryItems = reserveOnOrder(order.getInventoryItems(), item, quantity, now);
		ServiceOrder withItem = startDiagnosisOnFirstItem(order, ServiceOrderAction.ADD_INVENTORY_ITEM,
				order.getRepairJobs(), inventoryItems, command.employeeId(), now);
		InventoryItem withReservation = new InventoryItem(item.getId(), item.getName(), item.getDescription(),
				item.getType(), item.getUnitOfMeasure(), item.getUnitPrice(), item.getOnHandQuantity(),
				item.getReservedQuantity().plus(quantity), item.getVersion());
		ServiceOrder saved = transactionService.inTransaction(() -> {
			inventoryItemService.save(withReservation);
			return serviceOrderService.save(withItem);
		});
		List<DomainEvent> events = new ArrayList<>();
		events.add(new InventoryItemReserved(order.getId(), item.getId(), quantity, command.employeeId(), now));
		events.addAll(statusChanges(order, saved));
		domainEventService.publish(events);
		return saved;
	}

	/**
	 * "Finaliza o diagnóstico no sistema" (fluxo 1.5) → evento "Diagnóstico finalizado" →
	 * política "Quando o diagnóstico é finalizado o status muda para Aguardando Aprovação e
	 * gera o orçamento". Só uma OS em diagnóstico pode ter o diagnóstico finalizado: numa OS
	 * recebida ele ainda não começou (nenhum item foi incluído), e depois dele já terminou.
	 * <p>
	 * O fim do diagnóstico, o status {@code AWAITING_APPROVAL} e o orçamento pendente,
	 * com os totais das linhas da OS pelo preço congelado na inclusão (ADR-0025), formam
	 * uma só instância nova da OS. Como o orçamento é entidade interna do agregado, a
	 * gravação da OS já leva tudo numa transação (ADR-0006); nenhum outro agregado muda. O
	 * mecânico responsável não muda: qualquer funcionário pode finalizar na fase 1.
	 * <p>
	 * Depois de gravada a OS, os eventos "Diagnóstico finalizado", a mudança de status e
	 * "Orçamento gerado" são publicados (ADR-0031), e a política "Quando orçamento da OS é
	 * gerado, enviar notificação para o email do cliente solicitando aprovação"
	 * ({@link CustomerNotificationApplication}) manda o orçamento ao cliente. O envio fica fora da
	 * transação (ADR-0006, ADR-0026): uma falha do provedor não desfaz o fim do diagnóstico
	 * e só aparece no resultado.
	 */
	public FinishDiagnosisResult finishDiagnosis(FinishDiagnosisCommand command) {
		ServiceOrder order = findExisting(command.serviceOrderId());
		requireAllowed(order, ServiceOrderAction.FINISH_DIAGNOSIS);
		Instant now = clock.instant();
		Quote quote = Quote.generate(order.getId(), order.getRepairJobs(), order.getInventoryItems(), now);
		ServiceOrderStatus awaitingApprovalStatus = ServiceOrderAction.FINISH_DIAGNOSIS.getResultingStatus();
		ServiceOrder awaitingApproval = serviceOrderService.save(new ServiceOrder(order.getId(),
				order.getCustomerId(), order.getVehicleId(), order.getMechanicId(), awaitingApprovalStatus,
				order.getNotes(), order.getOpenedAt(), order.getDiagnosisStartedAt(), now, null, null, null, null,
				order.getRepairJobs(), order.getInventoryItems(), quote,
				historyWith(order, awaitingApprovalStatus, now, command.employeeId()), order.getVersion()));
		List<DomainEvent> events = new ArrayList<>();
		events.add(new DiagnosisFinished(order.getId(), command.employeeId(), now));
		events.addAll(statusChanges(order, awaitingApproval));
		events.add(new QuoteGenerated(order.getId(), quote.getTotalAmount(), now));
		boolean sent = domainEventService.publish(events);
		return new FinishDiagnosisResult(awaitingApproval, sent);
	}

	/**
	 * A OS com os itens novos. Política "Quando o primeiro item é adicionado a uma OS
	 * recebida, o diagnóstico é iniciado e o status muda para Em diagnóstico" (ADR-0022,
	 * que substitui o comando "Inicia o diagnóstico no sistema" do board): numa OS
	 * {@code RECEIVED}, quem adiciona o item passa a ser o mecânico responsável e o
	 * diagnóstico começa agora. Numa OS já em diagnóstico, mecânico e início não mudam. O
	 * status é o resultante da ação de inclusão ({@link ServiceOrderAction#getResultingStatus()}).
	 */
	private static ServiceOrder startDiagnosisOnFirstItem(ServiceOrder order, ServiceOrderAction action,
			List<ServiceOrderRepairJob> repairJobs, List<ServiceOrderInventoryItem> inventoryItems, UUID employeeId,
			Instant now) {
		boolean received = order.getStatus() == ServiceOrderStatus.RECEIVED;
		return new ServiceOrder(order.getId(), order.getCustomerId(), order.getVehicleId(),
				received ? employeeId : order.getMechanicId(), action.getResultingStatus(), order.getNotes(),
				order.getOpenedAt(), received ? now : order.getDiagnosisStartedAt(), null, null, null, null, null,
				repairJobs, inventoryItems, null, historyWith(order, action.getResultingStatus(), now, employeeId),
				order.getVersion());
	}

	/** As linhas de peças/insumos da OS com a reserva nova: somada à linha do item, ou numa linha nova. */
	private static List<ServiceOrderInventoryItem> reserveOnOrder(List<ServiceOrderInventoryItem> current,
			InventoryItem item, Quantity quantity, Instant now) {
		List<ServiceOrderInventoryItem> items = new ArrayList<>();
		boolean added = false;
		for (ServiceOrderInventoryItem line : current) {
			if (line.getInventoryItemId().equals(item.getId())) {
				items.add(new ServiceOrderInventoryItem(line.getId(), line.getInventoryItemId(), line.getName(),
						line.getUnitPrice(), line.getReservedQuantity().plus(quantity), null,
						InventoryItemUsageStatus.RESERVED, line.getAddedAt(), null));
				added = true;
			}
			else {
				items.add(line);
			}
		}
		if (!added) {
			items.add(new ServiceOrderInventoryItem(UUID.randomUUID(), item.getId(), item.getName(),
					item.getUnitPrice(), quantity, null, InventoryItemUsageStatus.RESERVED, now, null));
		}
		return items;
	}

	private ServiceOrder findExisting(UUID serviceOrderId) {
		return serviceOrderService.findServiceOrder(serviceOrderId)
			.orElseThrow(() -> new NotFoundException(ServiceOrderApplication.SERVICE_ORDER_NOT_FOUND_MESSAGE));
	}

}
