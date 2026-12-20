package com.techchallenge.autorepair.core.application;

import java.time.Clock;
import java.util.UUID;

import com.techchallenge.autorepair.core.domain.commands.serviceorder.OpenServiceOrderCommand;
import com.techchallenge.autorepair.core.domain.entities.ServiceOrder;
import com.techchallenge.autorepair.core.domain.entities.Vehicle;
import com.techchallenge.autorepair.core.domain.exceptions.DomainException;
import com.techchallenge.autorepair.core.domain.exceptions.NotFoundException;
import com.techchallenge.autorepair.core.services.CustomerService;
import com.techchallenge.autorepair.core.services.ServiceOrderService;
import com.techchallenge.autorepair.core.services.VehicleService;

/**
 * Casos de uso da ordem de serviço (fluxo 1 do Event Storming). Por enquanto, a abertura:
 * "Inicializa ordem de serviço", que leva a OS ao status {@code RECEIVED}.
 * <p>
 * Recebe os comandos já válidos (ADR-0017) e confere as regras que dependem dos dados
 * gravados. Cliente e veículo são outros agregados, consultados pelo
 * {@link CustomerService} e pelo {@link VehicleService} e referenciados na OS só pelo id.
 * As datas dos marcos vêm do {@link Clock} recebido, para que os testes controlem o tempo.
 */
public class ServiceOrderApplication {

	static final String CUSTOMER_NOT_FOUND_MESSAGE = "Cliente não encontrado. Cadastre o cliente antes de abrir a OS.";
	static final String VEHICLE_NOT_FOUND_MESSAGE = "Veículo não encontrado. Cadastre o veículo antes de abrir a OS.";
	static final String VEHICLE_OF_ANOTHER_CUSTOMER_MESSAGE = "O veículo com esta placa pertence a outro cliente. "
			+ "Faça a transferência do veículo antes de abrir a OS.";
	static final String VEHICLE_HAS_OPEN_SERVICE_ORDER_MESSAGE = "O veículo já tem uma OS em aberto.";

	private final ServiceOrderService serviceOrderService;
	private final CustomerService customerService;
	private final VehicleService vehicleService;
	private final Clock clock;

	public ServiceOrderApplication(ServiceOrderService serviceOrderService, CustomerService customerService,
			VehicleService vehicleService, Clock clock) {
		this.serviceOrderService = serviceOrderService;
		this.customerService = customerService;
		this.vehicleService = vehicleService;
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

}
