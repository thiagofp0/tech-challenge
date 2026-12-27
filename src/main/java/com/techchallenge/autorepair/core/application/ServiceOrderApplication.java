package com.techchallenge.autorepair.core.application;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import com.techchallenge.autorepair.core.domain.base.events.DomainEvent;
import com.techchallenge.autorepair.core.domain.base.query.pagination.Page;

import com.techchallenge.autorepair.core.domain.commands.serviceorder.AddInventoryItemCommand;
import com.techchallenge.autorepair.core.domain.commands.serviceorder.AddRequestedRepairJobCommand;
import com.techchallenge.autorepair.core.domain.commands.serviceorder.AddUnrequestedRepairJobCommand;
import com.techchallenge.autorepair.core.domain.commands.serviceorder.CheckServiceOrderStatusCommand;
import com.techchallenge.autorepair.core.domain.commands.serviceorder.DecideQuoteCommand;
import com.techchallenge.autorepair.core.domain.commands.serviceorder.DeliverVehicleCommand;
import com.techchallenge.autorepair.core.domain.commands.serviceorder.FinishDiagnosisCommand;
import com.techchallenge.autorepair.core.domain.commands.serviceorder.FinishExecutionCommand;
import com.techchallenge.autorepair.core.domain.commands.serviceorder.OpenServiceOrderCommand;
import com.techchallenge.autorepair.core.domain.commands.serviceorder.ReleaseInventoryItemReservationCommand;
import com.techchallenge.autorepair.core.domain.commands.serviceorder.ReviewQuoteCommand;
import com.techchallenge.autorepair.core.domain.commands.serviceorder.SearchServiceOrdersCommand;
import com.techchallenge.autorepair.core.domain.commands.serviceorder.StartExecutionCommand;
import com.techchallenge.autorepair.core.domain.commands.serviceorder.UseInventoryItemCommand;
import com.techchallenge.autorepair.core.domain.commands.serviceorder.ViewServiceOrderDetailsCommand;
import com.techchallenge.autorepair.core.domain.entities.Customer;
import com.techchallenge.autorepair.core.domain.entities.InventoryItem;
import com.techchallenge.autorepair.core.domain.entities.Quote;
import com.techchallenge.autorepair.core.domain.entities.RepairJob;
import com.techchallenge.autorepair.core.domain.entities.ServiceOrder;
import com.techchallenge.autorepair.core.domain.entities.ServiceOrderInventoryItem;
import com.techchallenge.autorepair.core.domain.entities.ServiceOrderRepairJob;
import com.techchallenge.autorepair.core.domain.entities.ServiceOrderStatusChange;
import com.techchallenge.autorepair.core.domain.entities.Vehicle;
import com.techchallenge.autorepair.core.domain.enums.InventoryItemUsageStatus;
import com.techchallenge.autorepair.core.domain.enums.QuoteStatus;
import com.techchallenge.autorepair.core.domain.enums.ServiceOrderAction;
import com.techchallenge.autorepair.core.domain.enums.ServiceOrderStatus;
import com.techchallenge.autorepair.core.domain.enums.UnitOfMeasure;
import com.techchallenge.autorepair.core.domain.events.DiagnosisFinished;
import com.techchallenge.autorepair.core.domain.events.ExecutionFinished;
import com.techchallenge.autorepair.core.domain.events.ExecutionStarted;
import com.techchallenge.autorepair.core.domain.events.InventoryItemReservationReleased;
import com.techchallenge.autorepair.core.domain.events.InventoryItemReserved;
import com.techchallenge.autorepair.core.domain.events.InventoryItemUsed;
import com.techchallenge.autorepair.core.domain.events.QuoteApproved;
import com.techchallenge.autorepair.core.domain.events.QuoteGenerated;
import com.techchallenge.autorepair.core.domain.events.QuoteRejected;
import com.techchallenge.autorepair.core.domain.events.RequestedRepairJobAdded;
import com.techchallenge.autorepair.core.domain.events.ServiceOrderOpened;
import com.techchallenge.autorepair.core.domain.events.ServiceOrderStatusChanged;
import com.techchallenge.autorepair.core.domain.events.StockDeducted;
import com.techchallenge.autorepair.core.domain.events.UnrequestedRepairJobAdded;
import com.techchallenge.autorepair.core.domain.events.VehicleDelivered;
import com.techchallenge.autorepair.core.domain.exceptions.DomainException;
import com.techchallenge.autorepair.core.domain.exceptions.InvalidServiceOrderTransitionException;
import com.techchallenge.autorepair.core.domain.exceptions.NotFoundException;
import com.techchallenge.autorepair.core.domain.valueobjects.Quantity;
import com.techchallenge.autorepair.core.services.CustomerService;
import com.techchallenge.autorepair.core.services.InventoryItemService;
import com.techchallenge.autorepair.core.services.DomainEventService;
import com.techchallenge.autorepair.core.services.RepairJobService;
import com.techchallenge.autorepair.core.services.ServiceOrderService;
import com.techchallenge.autorepair.core.services.TransactionService;
import com.techchallenge.autorepair.core.services.VehicleService;

/**
 * Casos de uso da ordem de serviço (fluxo 1 do Event Storming): a abertura ("Inicializa
 * ordem de serviço", que leva a OS ao status {@code RECEIVED}) e a inclusão dos serviços
 * solicitados e não solicitados pelo cliente e das peças/insumos, que inicia o diagnóstico
 * (ADR-0022), o fim do diagnóstico, que gera o orçamento, a decisão do cliente sobre o
 * orçamento, o início e o fim da execução, com o uso ou não de cada peça/insumo reservada, e
 * a entrega do veículo. Cada comando leva a OS
 * ao status seguinte da máquina de estados (ADR-0006) e recusa os status de onde ela não
 * pode partir ({@link ServiceOrderAction}) com uma
 * {@link InvalidServiceOrderTransitionException}, que diz a ação tentada e o status atual.
 * O status novo é o resultante da ação na mesma tabela (a política do Event Storming,
 * issue #34); nenhum comando recebe o status de quem o chama. Só a decisão do orçamento,
 * cujo resultado depende da decisão do cliente, escolhe o status aqui (ADR-0027).
 * <p>
 * Recebe os comandos já válidos (ADR-0017) e confere as regras que dependem dos dados
 * gravados. Cliente, veículo, serviço do catálogo e peça/insumo são outros agregados,
 * consultados pelos respectivos Services e referenciados na OS só pelo id. Quando um
 * comando grava mais de um agregado, a transação é delimitada pelo
 * {@link TransactionService} (ADR-0024).
 * As datas dos marcos vêm do {@link Clock} recebido, para que os testes controlem o tempo.
 */
public class ServiceOrderApplication {

	static final String CUSTOMER_NOT_FOUND_MESSAGE = "Cliente não encontrado. Cadastre o cliente antes de abrir a OS.";
	static final String VEHICLE_NOT_FOUND_MESSAGE = "Veículo não encontrado. Cadastre o veículo antes de abrir a OS.";
	static final String VEHICLE_OF_ANOTHER_CUSTOMER_MESSAGE = "O veículo com esta placa pertence a outro cliente. "
			+ "Faça a transferência do veículo antes de abrir a OS.";
	static final String VEHICLE_HAS_OPEN_SERVICE_ORDER_MESSAGE = "O veículo já tem uma OS em aberto.";
	static final String SERVICE_ORDER_NOT_FOUND_MESSAGE = "Ordem de serviço não encontrada.";
	static final String REPAIR_JOB_NOT_FOUND_MESSAGE = "Serviço não encontrado.";
	static final String INACTIVE_REPAIR_JOB_MESSAGE = "O serviço está inativo e não pode ser adicionado a novas OS.";
	static final String REPAIR_JOB_ALREADY_ADDED_MESSAGE = "O serviço já está na OS.";
	static final String INVENTORY_ITEM_NOT_FOUND_MESSAGE = "Peça/insumo não encontrada.";
	static final String INSUFFICIENT_STOCK_MESSAGE = "Estoque insuficiente da peça/insumo. Quantidade disponível: ";
	static final String INVENTORY_ITEM_NOT_ON_ORDER_MESSAGE = "A peça/insumo não está nesta OS.";
	static final String INVENTORY_ITEM_ALREADY_USED_MESSAGE = "A peça/insumo já foi utilizada nesta OS.";
	static final String RESERVATION_ALREADY_RELEASED_MESSAGE = "A reserva da peça/insumo nesta OS já foi liberada.";
	static final String USED_MORE_THAN_RESERVED_MESSAGE = "A quantidade usada não pode ser maior que a reservada para "
			+ "a OS. Quantidade reservada: ";
	static final String SERVICE_ORDER_CUSTOMER_NOT_FOUND_MESSAGE = "Cliente da OS não encontrado.";
	static final String SERVICE_ORDER_VEHICLE_NOT_FOUND_MESSAGE = "Veículo da OS não encontrado.";
	static final String INVALID_DECISION_LINK_MESSAGE = "Link de decisão inválido.";
	static final String QUOTE_ALREADY_APPROVED_MESSAGE = "O orçamento desta OS já foi aprovado.";
	static final String QUOTE_ALREADY_REJECTED_MESSAGE = "O orçamento desta OS já foi reprovado.";
	static final String FILTER_CUSTOMER_NOT_FOUND_MESSAGE = "Cliente não encontrado.";
	static final String FILTER_VEHICLE_NOT_FOUND_MESSAGE = "Veículo não encontrado.";
	static final String STATUS_QUERY_NOT_FOUND_MESSAGE = "Não encontramos um veículo com esta placa para este documento. "
			+ "Confira os dados informados.";

	// Dicas que completam a mensagem de transição inválida (InvalidServiceOrderTransitionException)
	static final String ITEMS_ONLY_UNTIL_DIAGNOSIS_FINISHED_HINT = "Serviços e peças só podem ser adicionados "
			+ "até o fim do diagnóstico, que gera o orçamento.";
	static final String DIAGNOSIS_NOT_STARTED_HINT = "O diagnóstico ainda não foi iniciado: adicione um serviço "
			+ "ou uma peça antes.";
	static final String DIAGNOSIS_ALREADY_FINISHED_HINT = "O diagnóstico já foi finalizado.";
	static final String DIAGNOSIS_NOT_FINISHED_HINT = "O diagnóstico ainda não foi finalizado.";
	static final String QUOTE_NOT_APPROVED_HINT = "O orçamento ainda não foi aprovado pelo cliente.";
	static final String EXECUTION_ALREADY_STARTED_HINT = "A execução já foi iniciada.";
	static final String EXECUTION_NOT_STARTED_HINT = "A execução ainda não foi iniciada.";
	static final String SERVICE_ORDER_ALREADY_FINISHED_HINT = "A OS já foi finalizada.";
	static final String SERVICE_ORDER_NOT_FINISHED_HINT = "O veículo só pode ser entregue depois de a OS ser "
			+ "finalizada.";
	static final String VEHICLE_ALREADY_DELIVERED_HINT = "O veículo já foi entregue.";

	private final ServiceOrderService serviceOrderService;
	private final CustomerService customerService;
	private final VehicleService vehicleService;
	private final RepairJobService repairJobService;
	private final InventoryItemService inventoryItemService;
	private final TransactionService transactionService;
	private final DomainEventService domainEventService;
	private final Clock clock;

	public ServiceOrderApplication(ServiceOrderService serviceOrderService, CustomerService customerService,
			VehicleService vehicleService, RepairJobService repairJobService,
			InventoryItemService inventoryItemService, TransactionService transactionService,
			DomainEventService domainEventService, Clock clock) {
		this.serviceOrderService = serviceOrderService;
		this.customerService = customerService;
		this.vehicleService = vehicleService;
		this.repairJobService = repairJobService;
		this.inventoryItemService = inventoryItemService;
		this.transactionService = transactionService;
		this.domainEventService = domainEventService;
		this.clock = clock;
	}

	/**
	 * "Inicializa ordem de serviço" (fluxo 1.3): só depois de o cliente ser identificado
	 * pelo documento (1.1) e o veículo pela placa entre os veículos dele (1.2). Se um deles
	 * não estiver cadastrado, o atendente faz o cadastro antes. Um veículo tem no máximo uma
	 * OS em aberto (não entregue). A OS nasce em {@code RECEIVED} (política "Quando iniciar
	 * a OS alterar o status para Recebida").
	 */
	public ServiceOrder openServiceOrder(OpenServiceOrderCommand command) {
		UUID customerId = customerService.findCustomerIdByDocument(command.customerDocument())
			.orElseThrow(() -> new NotFoundException(CUSTOMER_NOT_FOUND_MESSAGE));
		Vehicle vehicle = vehicleService.findVehicleIdByLicensePlate(command.licensePlate())
			.flatMap(vehicleService::findVehicle)
			.orElseThrow(() -> new NotFoundException(VEHICLE_NOT_FOUND_MESSAGE));
		if (!vehicle.getCustomerId().equals(customerId)) {
			throw new DomainException(VEHICLE_OF_ANOTHER_CUSTOMER_MESSAGE);
		}
		if (serviceOrderService.hasOpenServiceOrder(vehicle.getId())) {
			throw new DomainException(VEHICLE_HAS_OPEN_SERVICE_ORDER_MESSAGE);
		}
		ServiceOrder opened = serviceOrderService.save(ServiceOrder.open(customerId, vehicle.getId(), command.notes(),
				clock.instant(), command.employeeId()));
		List<DomainEvent> events = new ArrayList<>();
		events.add(new ServiceOrderOpened(opened.getId(), customerId, vehicle.getId(), command.employeeId(),
				opened.getOpenedAt()));
		events.addAll(statusChanges(null, opened));
		domainEventService.publish(events);
		return opened;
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
	 * é feita se houver disponível suficiente. Os itens só entram até o fim do diagnóstico,
	 * e numa OS recebida a inclusão inicia o diagnóstico ({@link #startDiagnosisOnFirstItem}).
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
			.orElseThrow(() -> new NotFoundException(INVENTORY_ITEM_NOT_FOUND_MESSAGE));
		Quantity quantity = command.quantity();
		if (!item.getUnitOfMeasure().accepts(quantity)) {
			throw new DomainException(UnitOfMeasure.WHOLE_QUANTITIES_ONLY_MESSAGE);
		}
		if (item.getAvailableQuantity().isLessThan(quantity)) {
			throw new DomainException(INSUFFICIENT_STOCK_MESSAGE + describe(item.getAvailableQuantity()) + ".");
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
	 * ({@link CustomerNotificationPolicy}) manda o orçamento ao cliente. O envio fica fora da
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
	 * Abertura do link de decisão do orçamento (ADR-0026): o resumo que o cliente confere
	 * antes de confirmar a decisão. Só lê; abrir o link não decide nada, para um leitor de
	 * e-mail que abre os links sozinho não aprovar nem reprovar o orçamento. Um orçamento
	 * já decidido também é mostrado, com a situação dele.
	 */
	public QuoteReview reviewQuote(ReviewQuoteCommand command) {
		ServiceOrder order = findByDecisionToken(command.decisionToken());
		Customer customer = findCustomerOf(order);
		Vehicle vehicle = findVehicleOf(order);
		return new QuoteReview(order, customer, vehicle);
	}

	/**
	 * "Avalia o orçamento da OS e responde o email com a decisão" (fluxos 1.6 e 2; ADR-0010):
	 * o cliente confirma, pelo link de decisão, a aprovação ou a reprovação. O orçamento
	 * precisa estar pendente: depois da decisão, o mesmo link só mostra o que foi decidido.
	 * Um orçamento pendente só existe numa OS {@code AWAITING_APPROVAL} (o construtor da OS
	 * garante), então a situação do orçamento basta.
	 * <ul>
	 * <li><b>"Orçamento aprovado":</b> o orçamento fica {@code APPROVED} com a data da
	 * decisão, e a OS continua aguardando, agora o mecânico iniciar a execução (fluxo 1.7).
	 * As peças/insumos continuam reservados.</li>
	 * <li><b>"Orçamento reprovado":</b> nada será executado, então a OS vai direto para
	 * {@code FINISHED} (ADR-0027) e todas as reservas dela são liberadas (ADR-0009): cada
	 * linha vira {@code RELEASED}, e a quantidade reservada de cada peça/insumo do estoque
	 * diminui, sem mudar a quantidade em mãos.</li>
	 * </ul>
	 * Na reprovação, a OS e as peças/insumos são agregados diferentes gravados na mesma
	 * transação (ADR-0024): uma reserva liberada na OS e presa no estoque, ou o contrário,
	 * deixaria o disponível errado. Se outra operação mudou a OS ou um item nesse
	 * meio-tempo (ex.: dois cliques no botão), o lock otimista recusa a gravação.
	 * <p>
	 * Depois da gravação, os eventos "Orçamento aprovado" ou "Orçamento reprovado" são
	 * publicados (ADR-0031); na reprovação, também a liberação de cada reserva e a mudança
	 * de status para {@code FINISHED}, à qual reage a política "Quando o serviço é
	 * Finalizado, o cliente é notificado por email" (fluxo 1.9; issue #101): o cliente fica
	 * sabendo que a OS foi finalizada sem a execução e que o veículo pode ser retirado. Como
	 * no orçamento (ADR-0026), o envio fica fora da transação e uma falha do provedor não
	 * desfaz a reprovação: fica só no log, sem aparecer para o cliente, que está na página
	 * da decisão.
	 */
	public ServiceOrder decideQuote(DecideQuoteCommand command) {
		ServiceOrder order = findByDecisionToken(command.decisionToken());
		Quote quote = order.getQuote().orElseThrow(() -> new NotFoundException(INVALID_DECISION_LINK_MESSAGE));
		if (quote.getStatus() == QuoteStatus.APPROVED) {
			throw new DomainException(QUOTE_ALREADY_APPROVED_MESSAGE);
		}
		if (quote.getStatus() == QuoteStatus.REJECTED) {
			throw new DomainException(QUOTE_ALREADY_REJECTED_MESSAGE);
		}
		Instant now = clock.instant();
		Quote decided = new Quote(quote.getServiceOrderId(), quote.getServicesTotal(), quote.getPartsTotal(),
				command.decision(), quote.getGeneratedAt(), now);
		if (command.decision() == QuoteStatus.APPROVED) {
			ServiceOrder approved = serviceOrderService.save(withQuote(order, ServiceOrderStatus.AWAITING_APPROVAL,
					order.getInventoryItems(), decided, now));
			domainEventService.publish(List.of(new QuoteApproved(order.getId(), now)));
			return approved;
		}
		List<InventoryItem> stockReleased = stockWithoutPendingReservations(order);
		ServiceOrder finished = withQuote(order, ServiceOrderStatus.FINISHED, releasePendingReservations(order, now),
				decided, now);
		ServiceOrder saved = saveWithStock(finished, stockReleased);
		List<DomainEvent> events = new ArrayList<>();
		events.add(new QuoteRejected(order.getId(), now));
		events.addAll(reservationsReleased(order, now));
		events.addAll(statusChanges(order, saved));
		domainEventService.publish(events);
		return saved;
	}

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
	 * utilizada do item no estoque" → evento "Diminuiu x unidades da peça/insumo no
	 * estoque". Só durante a execução, e uma única vez para cada peça/insumo da OS.
	 * <p>
	 * A linha vira {@code USED} com a quantidade de fato usada, no máximo a reservada. No
	 * estoque, a quantidade em mãos diminui na usada e a reserva da linha é consumida
	 * inteira (ADR-0009): num uso parcial, a sobra volta ao disponível, com o evento da
	 * liberação dela. O orçamento, já aprovado, e o status da OS não mudam.
	 * <p>
	 * A OS e o estoque são dois agregados gravados na mesma transação (ADR-0024): um uso sem
	 * a baixa, ou o contrário, deixaria o estoque errado.
	 */
	public ServiceOrder useInventoryItem(UseInventoryItemCommand command) {
		ServiceOrder order = findExisting(command.serviceOrderId());
		requireAllowed(order, ServiceOrderAction.USE_INVENTORY_ITEM);
		ServiceOrderInventoryItem line = findReservedLine(order, command.inventoryItemId());
		InventoryItem item = findStockOf(line);
		Quantity used = command.quantity();
		if (!item.getUnitOfMeasure().accepts(used)) {
			throw new DomainException(UnitOfMeasure.WHOLE_QUANTITIES_ONLY_MESSAGE);
		}
		if (line.getReservedQuantity().isLessThan(used)) {
			throw new DomainException(
					USED_MORE_THAN_RESERVED_MESSAGE + describe(line.getReservedQuantity()) + ".");
		}
		Instant now = clock.instant();
		ServiceOrder withUsage = withResolvedLine(order, ServiceOrderAction.USE_INVENTORY_ITEM,
				resolved(line, InventoryItemUsageStatus.USED, used, now), now, command.employeeId());
		ServiceOrder saved = saveWithStock(withUsage, List.of(withoutReservation(item, line, used)));
		List<DomainEvent> events = new ArrayList<>();
		events.add(new InventoryItemUsed(order.getId(), item.getId(), used, command.employeeId(), now));
		events.add(new StockDeducted(item.getId(), order.getId(), used, now));
		Quantity leftover = line.getReservedQuantity().minus(used);
		if (!leftover.isZero()) {
			events.add(new InventoryItemReservationReleased(order.getId(), item.getId(), leftover, now));
		}
		domainEventService.publish(events);
		return saved;
	}

	/**
	 * "Não Utiliza peça/insumo na OS" (fluxo 3.1) → evento "Abdicou da reserva da
	 * peça/insumo". Só durante a execução, para uma peça/insumo ainda reservada na OS. A
	 * linha vira {@code RELEASED} e a reserva volta ao disponível, sem mudar a quantidade em
	 * mãos (ADR-0009). O status da OS não muda. Como no uso, a OS e o estoque são gravados na
	 * mesma transação (ADR-0024).
	 */
	public ServiceOrder releaseInventoryItemReservation(ReleaseInventoryItemReservationCommand command) {
		ServiceOrder order = findExisting(command.serviceOrderId());
		requireAllowed(order, ServiceOrderAction.RELEASE_INVENTORY_ITEM_RESERVATION);
		ServiceOrderInventoryItem line = findReservedLine(order, command.inventoryItemId());
		InventoryItem stockReleased = releaseReservation(line);
		Instant now = clock.instant();
		ServiceOrder withRelease = withResolvedLine(order, ServiceOrderAction.RELEASE_INVENTORY_ITEM_RESERVATION,
				resolved(line, InventoryItemUsageStatus.RELEASED, null, now), now, command.employeeId());
		ServiceOrder saved = saveWithStock(withRelease, List.of(stockReleased));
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
	 * "Sinaliza que veículo foi entregue no sistema" (fluxo 1.9) → evento "Veículo
	 * sinalizado como entregue" → política "Quando o veículo é retirado da oficina status
	 * muda para Entregue". Só uma OS finalizada, pelo serviço concluído ou pelo orçamento
	 * reprovado, pode ser entregue. {@code DELIVERED} é o status final: a OS deixa de estar
	 * em aberto e o veículo pode ter uma OS nova.
	 */
	public ServiceOrder deliverVehicle(DeliverVehicleCommand command) {
		ServiceOrder order = findExisting(command.serviceOrderId());
		requireAllowed(order, ServiceOrderAction.DELIVER_VEHICLE);
		Instant now = clock.instant();
		ServiceOrder delivered = serviceOrderService.save(nextState(order,
				ServiceOrderAction.DELIVER_VEHICLE.getResultingStatus(), order.getInventoryItems(),
				order.getQuote().orElseThrow(), order.getExecutionStartedAt(), order.getExecutionFinishedAt(),
				order.getFinishedAt(), now, now, command.employeeId()));
		List<DomainEvent> events = new ArrayList<>();
		events.add(new VehicleDelivered(order.getId(), command.employeeId(), now));
		events.addAll(statusChanges(order, delivered));
		domainEventService.publish(events);
		return delivered;
	}

	/**
	 * Os eventos "Status da OS alterado" das transições que o comando acrescentou ao
	 * histórico (ADR-0030): as mudanças de {@code after} além das que {@code before} já
	 * tinha; todas, na abertura ({@code before} nulo).
	 */
	private static List<DomainEvent> statusChanges(ServiceOrder before, ServiceOrder after) {
		int known = before == null ? 0 : before.getStatusHistory().size();
		return after.getStatusHistory()
			.stream()
			.skip(known)
			.<DomainEvent>map(change -> new ServiceOrderStatusChanged(after.getId(), change.getFromStatus(),
					change.getToStatus(), change.getChangedBy(), change.getChangedAt()))
			.toList();
	}

	/** Um evento de liberação para cada linha que ainda estava reservada na OS. */
	private static List<DomainEvent> reservationsReleased(ServiceOrder order, Instant now) {
		return order.getInventoryItems()
			.stream()
			.filter(ServiceOrderInventoryItem::isReserved)
			.<DomainEvent>map(line -> new InventoryItemReservationReleased(order.getId(), line.getInventoryItemId(),
					line.getReservedQuantity(), now))
			.toList();
	}

	/**
	 * As linhas de peças/insumos da OS com as reservas pendentes liberadas: cada linha ainda
	 * {@code RESERVED} vira {@code RELEASED} agora; as já utilizadas ou liberadas não mudam.
	 */
	private static List<ServiceOrderInventoryItem> releasePendingReservations(ServiceOrder order, Instant now) {
		return order.getInventoryItems()
			.stream()
			.map(line -> line.isReserved() ? resolved(line, InventoryItemUsageStatus.RELEASED, null, now) : line)
			.toList();
	}

	/** A linha da OS com a decisão de uso tomada agora: utilizada, com a quantidade usada, ou liberada. */
	private static ServiceOrderInventoryItem resolved(ServiceOrderInventoryItem line,
			InventoryItemUsageStatus usageStatus, Quantity usedQuantity, Instant now) {
		return new ServiceOrderInventoryItem(line.getId(), line.getInventoryItemId(), line.getName(),
				line.getUnitPrice(), line.getReservedQuantity(), usedQuantity, usageStatus, line.getAddedAt(), now);
	}

	/** A OS em execução com a linha resolvida no lugar da reservada; o resto não muda. */
	private static ServiceOrder withResolvedLine(ServiceOrder order, ServiceOrderAction action,
			ServiceOrderInventoryItem resolvedLine, Instant now, UUID employeeId) {
		List<ServiceOrderInventoryItem> inventoryItems = order.getInventoryItems()
			.stream()
			.map(line -> line.equals(resolvedLine) ? resolvedLine : line)
			.toList();
		return nextState(order, action.getResultingStatus(), inventoryItems, order.getQuote().orElseThrow(),
				order.getExecutionStartedAt(), null, null, null, now, employeeId);
	}

	/** A linha da peça/insumo na OS, que ainda aguarda a decisão de uso; cada uma é decidida uma só vez. */
	private static ServiceOrderInventoryItem findReservedLine(ServiceOrder order, UUID inventoryItemId) {
		ServiceOrderInventoryItem line = order.getInventoryItems()
			.stream()
			.filter(candidate -> candidate.getInventoryItemId().equals(inventoryItemId))
			.findFirst()
			.orElseThrow(() -> new NotFoundException(INVENTORY_ITEM_NOT_ON_ORDER_MESSAGE));
		return switch (line.getUsageStatus()) {
			case RESERVED -> line;
			case USED -> throw new DomainException(INVENTORY_ITEM_ALREADY_USED_MESSAGE);
			case RELEASED -> throw new DomainException(RESERVATION_ALREADY_RELEASED_MESSAGE);
		};
	}

	/** As peças/insumos do estoque sem as reservas pendentes desta OS. */
	private List<InventoryItem> stockWithoutPendingReservations(ServiceOrder order) {
		return order.getInventoryItems()
			.stream()
			.filter(ServiceOrderInventoryItem::isReserved)
			.map(this::releaseReservation)
			.toList();
	}

	/**
	 * Grava as peças/insumos do estoque e a OS na mesma transação (ADR-0024): uma reserva
	 * liberada ou usada na OS e presa no estoque, ou o contrário, deixaria o disponível errado.
	 */
	private ServiceOrder saveWithStock(ServiceOrder order, List<InventoryItem> stock) {
		return transactionService.inTransaction(() -> {
			stock.forEach(inventoryItemService::save);
			return serviceOrderService.save(order);
		});
	}

	private Customer findCustomerOf(ServiceOrder order) {
		return customerService.findCustomer(order.getCustomerId())
			.orElseThrow(() -> new NotFoundException(SERVICE_ORDER_CUSTOMER_NOT_FOUND_MESSAGE));
	}

	private Vehicle findVehicleOf(ServiceOrder order) {
		return vehicleService.findVehicle(order.getVehicleId())
			.orElseThrow(() -> new NotFoundException(SERVICE_ORDER_VEHICLE_NOT_FOUND_MESSAGE));
	}

	/** A peça/insumo do estoque sem a reserva desta linha da OS; a quantidade em mãos não muda. */
	private InventoryItem releaseReservation(ServiceOrderInventoryItem line) {
		return withoutReservation(findStockOf(line), line, Quantity.zero());
	}

	private InventoryItem findStockOf(ServiceOrderInventoryItem line) {
		return inventoryItemService.findInventoryItem(line.getInventoryItemId())
			.orElseThrow(() -> new NotFoundException(INVENTORY_ITEM_NOT_FOUND_MESSAGE));
	}

	/**
	 * A peça/insumo do estoque sem a reserva desta linha da OS e com a baixa da quantidade
	 * usada, zero quando nada foi usado (tabela de operações da ADR-0009).
	 */
	private static InventoryItem withoutReservation(InventoryItem item, ServiceOrderInventoryItem line,
			Quantity used) {
		return new InventoryItem(item.getId(), item.getName(), item.getDescription(), item.getType(),
				item.getUnitOfMeasure(), item.getUnitPrice(), item.getOnHandQuantity().minus(used),
				item.getReservedQuantity().minus(line.getReservedQuantity()), item.getVersion());
	}

	/** A quantidade numa mensagem ao usuário, sem zeros à direita. */
	private static String describe(Quantity quantity) {
		return quantity.value().stripTrailingZeros().toPlainString();
	}

	/** A OS com o orçamento decidido; o resto do diagnóstico não muda e não há execução. */
	private static ServiceOrder withQuote(ServiceOrder order, ServiceOrderStatus status,
			List<ServiceOrderInventoryItem> inventoryItems, Quote quote, Instant decidedAt) {
		Instant finishedAt = status == ServiceOrderStatus.FINISHED ? decidedAt : null;
		// a decisão vem do cliente, pelo link do e-mail: a transição não tem funcionário (ADR-0027)
		return nextState(order, status, inventoryItems, quote, null, null, finishedAt, null, decidedAt, null);
	}

	/**
	 * A OS depois do diagnóstico, no status novo e com as datas da execução, da finalização
	 * e da entrega; o diagnóstico e os serviços não mudam. O construtor valida o estado
	 * novo inteiro.
	 */
	private static ServiceOrder nextState(ServiceOrder order, ServiceOrderStatus status,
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
	private static List<ServiceOrderStatusChange> historyWith(ServiceOrder order, ServiceOrderStatus status,
			Instant changedAt, UUID changedBy) {
		if (status == order.getStatus()) {
			return order.getStatusHistory();
		}
		List<ServiceOrderStatusChange> history = new ArrayList<>(order.getStatusHistory());
		history.add(new ServiceOrderStatusChange(UUID.randomUUID(), order.getStatus(), status, changedAt, changedBy));
		return history;
	}

	/** A OS cujo orçamento foi enviado com este token; um token desconhecido é um link inválido. */
	private ServiceOrder findByDecisionToken(String decisionToken) {
		UUID serviceOrderId = serviceOrderService.findServiceOrderIdByQuoteDecisionToken(decisionToken)
			.orElseThrow(() -> new NotFoundException(INVALID_DECISION_LINK_MESSAGE));
		return findExisting(serviceOrderId);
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

	/**
	 * "Listagem de OS", que inclui a "Tela de listagem de OS Recebidas" do mecânico (fluxo
	 * 1.4, issue #36). Os status do filtro chegam como texto e são convertidos aqui; um
	 * status desconhecido é recusado. Filtrando por um cliente ou um veículo, ele precisa
	 * existir, como na listagem de veículos.
	 */
	public Page<ServiceOrderSummary> searchServiceOrders(SearchServiceOrdersCommand command) {
		Set<ServiceOrderStatus> statuses = command.statuses()
			.stream()
			.map(ServiceOrderStatus::fromName)
			.collect(Collectors.toUnmodifiableSet());
		if (command.customerId() != null && customerService.findCustomer(command.customerId()).isEmpty()) {
			throw new NotFoundException(FILTER_CUSTOMER_NOT_FOUND_MESSAGE);
		}
		if (command.vehicleId() != null && vehicleService.findVehicle(command.vehicleId()).isEmpty()) {
			throw new NotFoundException(FILTER_VEHICLE_NOT_FOUND_MESSAGE);
		}
		return serviceOrderService.search(statuses, command.customerId(), command.vehicleId(), command.pagination());
	}

	/** "Detalhe da OS": a OS inteira, com os itens, o orçamento e o histórico (issue #36). */
	public ServiceOrder viewServiceOrderDetails(ViewServiceOrderDetailsCommand command) {
		return findExisting(command.serviceOrderId());
	}

	/**
	 * "Consulta pelo status da OS realizada na API" (fluxo 2.3, ADR-0007, issue #37): o
	 * cliente, sem login, informa o documento e a placa, e o par é a credencial. A consulta
	 * só é atendida se o veículo com aquela placa for do cliente com aquele documento, e
	 * devolve as OS desse veículo atendidas para esse cliente, das mais recentes para as
	 * mais antigas: depois de uma transferência, um dono não vê as OS do outro. Documento
	 * desconhecido, placa desconhecida e placa de outro cliente recebem a mesma resposta,
	 * para não revelar quais clientes ou placas estão cadastrados.
	 */
	public List<ServiceOrder> checkServiceOrderStatus(CheckServiceOrderStatusCommand command) {
		UUID customerId = customerService.findCustomerIdByDocument(command.customerDocument())
			.orElseThrow(() -> new NotFoundException(STATUS_QUERY_NOT_FOUND_MESSAGE));
		Vehicle vehicle = vehicleService.findVehicleIdByLicensePlate(command.licensePlate())
			.flatMap(vehicleService::findVehicle)
			.filter(found -> found.getCustomerId().equals(customerId))
			.orElseThrow(() -> new NotFoundException(STATUS_QUERY_NOT_FOUND_MESSAGE));
		return serviceOrderService.findServiceOrdersOfCustomerVehicle(customerId, vehicle.getId());
	}

	private ServiceOrder findExisting(UUID serviceOrderId) {
		return serviceOrderService.findServiceOrder(serviceOrderId)
			.orElseThrow(() -> new NotFoundException(SERVICE_ORDER_NOT_FOUND_MESSAGE));
	}

	/**
	 * Recusa a ação que não pode partir do status atual da OS ({@link ServiceOrderAction}):
	 * a exceção diz a ação tentada e o status, com a dica do que falta ou do que já
	 * aconteceu (issue #33).
	 */
	private static void requireAllowed(ServiceOrder order, ServiceOrderAction action) {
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
			case USE_INVENTORY_ITEM, RELEASE_INVENTORY_ITEM_RESERVATION, FINISH_EXECUTION -> status.isAtOrAfter(ServiceOrderStatus.FINISHED)
					? SERVICE_ORDER_ALREADY_FINISHED_HINT : EXECUTION_NOT_STARTED_HINT;
			case DELIVER_VEHICLE -> status == ServiceOrderStatus.DELIVERED ? VEHICLE_ALREADY_DELIVERED_HINT
					: SERVICE_ORDER_NOT_FINISHED_HINT;
		};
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

}
