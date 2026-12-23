package com.techchallenge.autorepair.core.application;

import java.util.Optional;
import java.util.UUID;

import com.techchallenge.autorepair.core.domain.entities.Customer;
import com.techchallenge.autorepair.core.domain.entities.ServiceOrder;
import com.techchallenge.autorepair.core.domain.entities.Vehicle;
import com.techchallenge.autorepair.core.domain.enums.ServiceOrderStatus;
import com.techchallenge.autorepair.core.domain.events.QuoteGenerated;
import com.techchallenge.autorepair.core.domain.events.ServiceOrderStatusChanged;
import com.techchallenge.autorepair.core.services.CustomerNotificationService;
import com.techchallenge.autorepair.core.services.CustomerService;
import com.techchallenge.autorepair.core.services.ServiceOrderService;
import com.techchallenge.autorepair.core.services.VehicleService;

/**
 * As políticas de notificação do cliente do Event Storming ("POL"; ADR-0031), que reagem
 * aos eventos da OS depois de o comando ser gravado (ADR-0026):
 * <ul>
 * <li>"Quando orçamento da OS é gerado, enviar notificação para o email do cliente
 * solicitando aprovação" reage a {@link QuoteGenerated} (fluxo 1.5);</li>
 * <li>"Quando o serviço é Finalizado, o cliente é notificado por email" reage a
 * {@link ServiceOrderStatusChanged} para {@code FINISHED}, pelos dois caminhos até lá: o
 * serviço executado e o orçamento reprovado (fluxo 1.9).</li>
 * </ul>
 * Lê a OS já gravada, o cliente e o veículo pelos Services e entrega o e-mail pelo
 * {@link CustomerNotificationService}. Cada reação diz se a política foi cumprida: uma
 * falha (provedor fora do ar, cliente ou veículo não encontrado) não desfaz o comando, já
 * confirmado, e só aparece no resultado. Sem Spring: registrada no {@code CoreConfig}.
 */
public class CustomerNotificationPolicy {

	private final ServiceOrderService serviceOrderService;
	private final CustomerService customerService;
	private final VehicleService vehicleService;
	private final CustomerNotificationService customerNotificationService;

	public CustomerNotificationPolicy(ServiceOrderService serviceOrderService, CustomerService customerService,
			VehicleService vehicleService, CustomerNotificationService customerNotificationService) {
		this.serviceOrderService = serviceOrderService;
		this.customerService = customerService;
		this.vehicleService = vehicleService;
		this.customerNotificationService = customerNotificationService;
	}

	/** Envia ao cliente o orçamento gerado, pedindo a aprovação. */
	public boolean onQuoteGenerated(QuoteGenerated event) {
		return notifyCustomer(event.serviceOrderId(), customerNotificationService::sendQuoteForApproval);
	}

	/** Avisa o cliente de que a OS foi finalizada; as outras transições não notificam. */
	public boolean onServiceOrderStatusChanged(ServiceOrderStatusChanged event) {
		if (event.toStatus() != ServiceOrderStatus.FINISHED) {
			return true;
		}
		return notifyCustomer(event.serviceOrderId(), customerNotificationService::notifyServiceOrderFinished);
	}

	private boolean notifyCustomer(UUID serviceOrderId, Notification notification) {
		Optional<ServiceOrder> order = serviceOrderService.findServiceOrder(serviceOrderId);
		Optional<Customer> customer = order.flatMap(found -> customerService.findCustomer(found.getCustomerId()));
		Optional<Vehicle> vehicle = order.flatMap(found -> vehicleService.findVehicle(found.getVehicleId()));
		if (order.isEmpty() || customer.isEmpty() || vehicle.isEmpty()) {
			return false;
		}
		return notification.send(customer.get(), vehicle.get(), order.get());
	}

	@FunctionalInterface
	private interface Notification {

		boolean send(Customer customer, Vehicle vehicle, ServiceOrder serviceOrder);

	}

}
