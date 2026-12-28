package com.techchallenge.autorepair.core.application;

import static com.techchallenge.autorepair.core.domain.rules.ServiceOrderTransitionRules.nextState;
import static com.techchallenge.autorepair.core.domain.rules.ServiceOrderTransitionRules.requireAllowed;
import static com.techchallenge.autorepair.core.domain.rules.ServiceOrderTransitionRules.statusChanges;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import com.techchallenge.autorepair.core.domain.base.events.DomainEvent;
import com.techchallenge.autorepair.core.domain.base.query.pagination.Page;
import com.techchallenge.autorepair.core.domain.commands.serviceorder.CheckServiceOrderStatusCommand;
import com.techchallenge.autorepair.core.domain.commands.serviceorder.DeliverVehicleCommand;
import com.techchallenge.autorepair.core.domain.commands.serviceorder.OpenServiceOrderCommand;
import com.techchallenge.autorepair.core.domain.commands.serviceorder.SearchServiceOrdersCommand;
import com.techchallenge.autorepair.core.domain.commands.serviceorder.ViewServiceOrderDetailsCommand;
import com.techchallenge.autorepair.core.domain.entities.ServiceOrder;
import com.techchallenge.autorepair.core.domain.entities.Vehicle;
import com.techchallenge.autorepair.core.domain.enums.ServiceOrderAction;
import com.techchallenge.autorepair.core.domain.enums.ServiceOrderStatus;
import com.techchallenge.autorepair.core.domain.events.ServiceOrderOpened;
import com.techchallenge.autorepair.core.domain.events.VehicleDelivered;
import com.techchallenge.autorepair.core.domain.exceptions.DomainException;
import com.techchallenge.autorepair.core.domain.exceptions.NotFoundException;
import com.techchallenge.autorepair.core.domain.results.ServiceOrderSummaryResult;
import com.techchallenge.autorepair.core.services.CustomerService;
import com.techchallenge.autorepair.core.services.DomainEventService;
import com.techchallenge.autorepair.core.services.ServiceOrderService;
import com.techchallenge.autorepair.core.services.VehicleService;

/**
 * Casos de uso da ordem de serviço como um todo: a abertura (fluxo 1.3 do Event Storming),
 * que leva a OS ao status {@code RECEIVED}, a entrega do veículo (1.9), que a encerra, a
 * listagem, o detalhe e a consulta de status pelo cliente (fluxo 2). O que acontece entre a
 * abertura e a entrega fica na Application de cada fase (ADR-0032):
 * {@link DiagnosisApplication}, {@link QuoteApplication} e {@link ExecutionApplication}.
 * <p>
 * Recebe os comandos já válidos (ADR-0017) e confere as regras que dependem dos dados
 * gravados. Cliente e veículo são outros agregados, consultados pelos respectivos Services e
 * referenciados na OS só pelo id. As datas dos marcos vêm do {@link Clock} recebido, para que
 * os testes controlem o tempo.
 */
public class ServiceOrderApplication {

	static final String CUSTOMER_NOT_FOUND_MESSAGE = "Cliente não encontrado. Cadastre o cliente antes de abrir a OS.";
	static final String VEHICLE_NOT_FOUND_MESSAGE = "Veículo não encontrado. Cadastre o veículo antes de abrir a OS.";
	static final String VEHICLE_OF_ANOTHER_CUSTOMER_MESSAGE = "O veículo com esta placa pertence a outro cliente. "
			+ "Faça a transferência do veículo antes de abrir a OS.";
	static final String VEHICLE_HAS_OPEN_SERVICE_ORDER_MESSAGE = "O veículo já tem uma OS em aberto.";
	static final String SERVICE_ORDER_NOT_FOUND_MESSAGE = "Ordem de serviço não encontrada.";
	static final String FILTER_CUSTOMER_NOT_FOUND_MESSAGE = "Cliente não encontrado.";
	static final String FILTER_VEHICLE_NOT_FOUND_MESSAGE = "Veículo não encontrado.";
	static final String STATUS_QUERY_NOT_FOUND_MESSAGE = "Não encontramos um veículo com esta placa para este documento. "
			+ "Confira os dados informados.";

	private final ServiceOrderService serviceOrderService;
	private final CustomerService customerService;
	private final VehicleService vehicleService;
	private final DomainEventService domainEventService;
	private final Clock clock;

	public ServiceOrderApplication(ServiceOrderService serviceOrderService, CustomerService customerService,
			VehicleService vehicleService, DomainEventService domainEventService, Clock clock) {
		this.serviceOrderService = serviceOrderService;
		this.customerService = customerService;
		this.vehicleService = vehicleService;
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
	 * "Listagem de OS", que inclui a "Tela de listagem de OS Recebidas" do mecânico (fluxo
	 * 1.4, issue #36). Os status do filtro chegam como texto e são convertidos aqui; um
	 * status desconhecido é recusado. Filtrando por um cliente ou um veículo, ele precisa
	 * existir, como na listagem de veículos.
	 */
	public Page<ServiceOrderSummaryResult> searchServiceOrders(SearchServiceOrdersCommand command) {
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

}
