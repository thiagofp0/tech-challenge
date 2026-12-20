package com.techchallenge.autorepair.core.application;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import com.techchallenge.autorepair.core.domain.commands.serviceorder.AddInventoryItemCommand;
import com.techchallenge.autorepair.core.domain.commands.serviceorder.AddRequestedRepairJobCommand;
import com.techchallenge.autorepair.core.domain.commands.serviceorder.AddUnrequestedRepairJobCommand;
import com.techchallenge.autorepair.core.domain.commands.serviceorder.FinishDiagnosisCommand;
import com.techchallenge.autorepair.core.domain.commands.serviceorder.OpenServiceOrderCommand;
import com.techchallenge.autorepair.core.domain.entities.Customer;
import com.techchallenge.autorepair.core.domain.entities.InventoryItem;
import com.techchallenge.autorepair.core.domain.entities.Quote;
import com.techchallenge.autorepair.core.domain.entities.RepairJob;
import com.techchallenge.autorepair.core.domain.entities.ServiceOrder;
import com.techchallenge.autorepair.core.domain.entities.ServiceOrderInventoryItem;
import com.techchallenge.autorepair.core.domain.entities.ServiceOrderRepairJob;
import com.techchallenge.autorepair.core.domain.entities.Vehicle;
import com.techchallenge.autorepair.core.domain.enums.InventoryItemUsageStatus;
import com.techchallenge.autorepair.core.domain.enums.ServiceOrderStatus;
import com.techchallenge.autorepair.core.domain.enums.UnitOfMeasure;
import com.techchallenge.autorepair.core.domain.exceptions.DomainException;
import com.techchallenge.autorepair.core.domain.exceptions.NotFoundException;
import com.techchallenge.autorepair.core.domain.valueobjects.Quantity;
import com.techchallenge.autorepair.core.services.CustomerService;
import com.techchallenge.autorepair.core.services.InventoryItemService;
import com.techchallenge.autorepair.core.services.QuoteNotificationService;
import com.techchallenge.autorepair.core.services.RepairJobService;
import com.techchallenge.autorepair.core.services.ServiceOrderService;
import com.techchallenge.autorepair.core.services.TransactionService;
import com.techchallenge.autorepair.core.services.VehicleService;

/**
 * Casos de uso da ordem de serviço (fluxo 1 do Event Storming): a abertura ("Inicializa
 * ordem de serviço", que leva a OS ao status {@code RECEIVED}) e a inclusão dos serviços
 * solicitados e não solicitados pelo cliente e das peças/insumos, que inicia o diagnóstico
 * (ADR-0022), e o fim do diagnóstico, que gera o orçamento.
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
	static final String ITEMS_ONLY_UNTIL_DIAGNOSIS_FINISHED_MESSAGE = "Serviços e peças só podem ser adicionados "
			+ "à OS até o fim do diagnóstico.";
	static final String INVENTORY_ITEM_NOT_FOUND_MESSAGE = "Peça/insumo não encontrada.";
	static final String INSUFFICIENT_STOCK_MESSAGE = "Estoque insuficiente da peça/insumo. Quantidade disponível: ";
	static final String DIAGNOSIS_NOT_STARTED_MESSAGE = "O diagnóstico da OS ainda não foi iniciado. "
			+ "Adicione um serviço ou uma peça antes de finalizá-lo.";
	static final String DIAGNOSIS_ALREADY_FINISHED_MESSAGE = "O diagnóstico da OS já foi finalizado.";
	static final String SERVICE_ORDER_CUSTOMER_NOT_FOUND_MESSAGE = "Cliente da OS não encontrado.";
	static final String SERVICE_ORDER_VEHICLE_NOT_FOUND_MESSAGE = "Veículo da OS não encontrado.";

	private final ServiceOrderService serviceOrderService;
	private final CustomerService customerService;
	private final VehicleService vehicleService;
	private final RepairJobService repairJobService;
	private final InventoryItemService inventoryItemService;
	private final TransactionService transactionService;
	private final QuoteNotificationService quoteNotificationService;
	private final Clock clock;

	public ServiceOrderApplication(ServiceOrderService serviceOrderService, CustomerService customerService,
			VehicleService vehicleService, RepairJobService repairJobService,
			InventoryItemService inventoryItemService, TransactionService transactionService,
			QuoteNotificationService quoteNotificationService, Clock clock) {
		this.serviceOrderService = serviceOrderService;
		this.customerService = customerService;
		this.vehicleService = vehicleService;
		this.repairJobService = repairJobService;
		this.inventoryItemService = inventoryItemService;
		this.transactionService = transactionService;
		this.quoteNotificationService = quoteNotificationService;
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
		return serviceOrderService
			.save(ServiceOrder.open(customerId, vehicle.getId(), command.notes(), clock.instant()));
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
		requireItemsCanBeAdded(order);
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
		return serviceOrderService.save(startDiagnosisOnFirstItem(order, repairJobs, order.getInventoryItems(),
				employeeId, now));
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
		requireItemsCanBeAdded(order);
		InventoryItem item = inventoryItemService.findInventoryItem(command.inventoryItemId())
			.orElseThrow(() -> new NotFoundException(INVENTORY_ITEM_NOT_FOUND_MESSAGE));
		Quantity quantity = command.quantity();
		if (!item.getUnitOfMeasure().accepts(quantity)) {
			throw new DomainException(UnitOfMeasure.WHOLE_QUANTITIES_ONLY_MESSAGE);
		}
		if (item.getAvailableQuantity().isLessThan(quantity)) {
			throw new DomainException(INSUFFICIENT_STOCK_MESSAGE
					+ item.getAvailableQuantity().value().stripTrailingZeros().toPlainString() + ".");
		}
		Instant now = clock.instant();
		List<ServiceOrderInventoryItem> inventoryItems = reserveOnOrder(order.getInventoryItems(), item, quantity, now);
		ServiceOrder withItem = startDiagnosisOnFirstItem(order, order.getRepairJobs(), inventoryItems,
				command.employeeId(), now);
		InventoryItem withReservation = new InventoryItem(item.getId(), item.getName(), item.getDescription(),
				item.getType(), item.getUnitOfMeasure(), item.getUnitPrice(), item.getOnHandQuantity(),
				item.getReservedQuantity().plus(quantity), item.getVersion());
		return transactionService.inTransaction(() -> {
			inventoryItemService.save(withReservation);
			return serviceOrderService.save(withItem);
		});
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
	 * Depois de gravada a OS, a política "Quando orçamento da OS é gerado, enviar
	 * notificação para o email do cliente solicitando aprovação" manda o orçamento ao
	 * cliente pelo {@link QuoteNotificationService}. O envio fica fora da transação
	 * (ADR-0006, ADR-0026): uma falha do provedor não desfaz o fim do diagnóstico e só
	 * aparece no resultado. O cliente e o veículo, que o e-mail cita, são lidos antes da
	 * gravação.
	 */
	public FinishDiagnosisResult finishDiagnosis(FinishDiagnosisCommand command) {
		ServiceOrder order = findExisting(command.serviceOrderId());
		if (order.getStatus() == ServiceOrderStatus.RECEIVED) {
			throw new DomainException(DIAGNOSIS_NOT_STARTED_MESSAGE);
		}
		if (order.getStatus() != ServiceOrderStatus.IN_DIAGNOSIS) {
			throw new DomainException(DIAGNOSIS_ALREADY_FINISHED_MESSAGE);
		}
		Customer customer = customerService.findCustomer(order.getCustomerId())
			.orElseThrow(() -> new NotFoundException(SERVICE_ORDER_CUSTOMER_NOT_FOUND_MESSAGE));
		Vehicle vehicle = vehicleService.findVehicle(order.getVehicleId())
			.orElseThrow(() -> new NotFoundException(SERVICE_ORDER_VEHICLE_NOT_FOUND_MESSAGE));
		Instant now = clock.instant();
		Quote quote = Quote.generate(order.getId(), order.getRepairJobs(), order.getInventoryItems(), now);
		ServiceOrder awaitingApproval = serviceOrderService.save(new ServiceOrder(order.getId(),
				order.getCustomerId(), order.getVehicleId(), order.getMechanicId(), ServiceOrderStatus.AWAITING_APPROVAL,
				order.getNotes(), order.getOpenedAt(), order.getDiagnosisStartedAt(), now, null, null, null, null,
				order.getRepairJobs(), order.getInventoryItems(), quote, order.getVersion()));
		boolean sent = quoteNotificationService.sendQuoteForApproval(customer, vehicle, awaitingApproval);
		return new FinishDiagnosisResult(awaitingApproval, sent);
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
			.orElseThrow(() -> new NotFoundException(SERVICE_ORDER_NOT_FOUND_MESSAGE));
	}

	/** "Itens da OS Somente no Diagnóstico": depois dele, o orçamento já foi gerado com os itens da OS. */
	private static void requireItemsCanBeAdded(ServiceOrder order) {
		if (order.getStatus() != ServiceOrderStatus.RECEIVED && order.getStatus() != ServiceOrderStatus.IN_DIAGNOSIS) {
			throw new DomainException(ITEMS_ONLY_UNTIL_DIAGNOSIS_FINISHED_MESSAGE);
		}
	}

	/**
	 * A OS com os itens novos. Política "Quando o primeiro item é adicionado a uma OS
	 * recebida, o diagnóstico é iniciado e o status muda para Em diagnóstico" (ADR-0022,
	 * que substitui o comando "Inicia o diagnóstico no sistema" do board): numa OS
	 * {@code RECEIVED}, quem adiciona o item passa a ser o mecânico responsável e o
	 * diagnóstico começa agora. Numa OS já em diagnóstico, mecânico e início não mudam.
	 */
	private static ServiceOrder startDiagnosisOnFirstItem(ServiceOrder order, List<ServiceOrderRepairJob> repairJobs,
			List<ServiceOrderInventoryItem> inventoryItems, UUID employeeId, Instant now) {
		boolean received = order.getStatus() == ServiceOrderStatus.RECEIVED;
		return new ServiceOrder(order.getId(), order.getCustomerId(), order.getVehicleId(),
				received ? employeeId : order.getMechanicId(), ServiceOrderStatus.IN_DIAGNOSIS, order.getNotes(),
				order.getOpenedAt(), received ? now : order.getDiagnosisStartedAt(), null, null, null, null, null,
				repairJobs, inventoryItems, null, order.getVersion());
	}

}
