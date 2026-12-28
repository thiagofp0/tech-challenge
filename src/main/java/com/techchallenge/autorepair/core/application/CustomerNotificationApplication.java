package com.techchallenge.autorepair.core.application;

import java.util.UUID;

import com.techchallenge.autorepair.core.domain.entities.Customer;
import com.techchallenge.autorepair.core.domain.entities.ServiceOrder;
import com.techchallenge.autorepair.core.domain.entities.Vehicle;
import com.techchallenge.autorepair.core.domain.enums.ServiceOrderStatus;
import com.techchallenge.autorepair.core.domain.events.QuoteGenerated;
import com.techchallenge.autorepair.core.domain.events.ServiceOrderStatusChanged;
import com.techchallenge.autorepair.core.domain.exceptions.NotFoundException;
import com.techchallenge.autorepair.core.services.CustomerNotificationService;
import com.techchallenge.autorepair.core.services.CustomerService;
import com.techchallenge.autorepair.core.services.ServiceOrderService;
import com.techchallenge.autorepair.core.services.VehicleService;

/**
 * Casos de uso da notificação do cliente por e-mail. Quem os dispara não é uma pessoa, e sim
 * as políticas do Event Storming ("POL"), que reagem aos eventos da OS depois de o comando ser
 * gravado (ADR-0026, ADR-0031); por isso a entrada é o evento, e não um Command Object:
 * <ul>
 * <li>"Quando orçamento da OS é gerado, enviar notificação para o email do cliente
 * solicitando aprovação" (fluxo 1.5): {@link #sendQuoteForApproval};</li>
 * <li>"Quando o serviço é Finalizado, o cliente é notificado por email" (fluxo 1.9):
 * {@link #notifyServiceOrderFinished}.</li>
 * </ul>
 * Cada caso de uso devolve se o e-mail foi entregue ao provedor. Uma falha não desfaz o
 * comando que gerou o evento, já confirmado: só aparece no resultado dele.
 */
public class CustomerNotificationApplication {

	static final String CUSTOMER_NOT_FOUND_MESSAGE = "Cliente da OS não encontrado.";
	static final String VEHICLE_NOT_FOUND_MESSAGE = "Veículo da OS não encontrado.";

	private final ServiceOrderService serviceOrderService;
	private final CustomerService customerService;
	private final VehicleService vehicleService;
	private final CustomerNotificationService customerNotificationService;

	public CustomerNotificationApplication(ServiceOrderService serviceOrderService, CustomerService customerService,
			VehicleService vehicleService, CustomerNotificationService customerNotificationService) {
		this.serviceOrderService = serviceOrderService;
		this.customerService = customerService;
		this.vehicleService = vehicleService;
		this.customerNotificationService = customerNotificationService;
	}

	/** Envia ao cliente o orçamento gerado, pedindo a aprovação. */
	public boolean sendQuoteForApproval(QuoteGenerated event) {
		ServiceOrder order = findExisting(event.serviceOrderId());
		return customerNotificationService.sendQuoteForApproval(findCustomerOf(order), findVehicleOf(order), order);
	}

	/**
	 * Avisa o cliente de que a OS foi finalizada, pelos dois caminhos até lá: o serviço
	 * executado e o orçamento reprovado. As outras transições de status não notificam.
	 */
	public boolean notifyServiceOrderFinished(ServiceOrderStatusChanged event) {
		if (event.toStatus() != ServiceOrderStatus.FINISHED) {
			return true;
		}
		ServiceOrder order = findExisting(event.serviceOrderId());
		return customerNotificationService.notifyServiceOrderFinished(findCustomerOf(order), findVehicleOf(order),
				order);
	}

	private ServiceOrder findExisting(UUID serviceOrderId) {
		return serviceOrderService.findServiceOrder(serviceOrderId)
			.orElseThrow(() -> new NotFoundException(ServiceOrderApplication.SERVICE_ORDER_NOT_FOUND_MESSAGE));
	}

	private Customer findCustomerOf(ServiceOrder order) {
		return customerService.findCustomer(order.getCustomerId())
			.orElseThrow(() -> new NotFoundException(CUSTOMER_NOT_FOUND_MESSAGE));
	}

	private Vehicle findVehicleOf(ServiceOrder order) {
		return vehicleService.findVehicle(order.getVehicleId())
			.orElseThrow(() -> new NotFoundException(VEHICLE_NOT_FOUND_MESSAGE));
	}

}
