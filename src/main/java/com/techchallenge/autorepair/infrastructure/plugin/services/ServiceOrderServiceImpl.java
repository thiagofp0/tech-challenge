package com.techchallenge.autorepair.infrastructure.plugin.services;

import java.util.Optional;
import java.util.UUID;

import com.techchallenge.autorepair.core.domain.entities.ServiceOrder;
import com.techchallenge.autorepair.core.repositories.ServiceOrderRepository;
import com.techchallenge.autorepair.core.services.ServiceOrderService;
import org.springframework.stereotype.Component;

/**
 * Operações técnicas da ordem de serviço (ADR-0016). Por enquanto todas vão ao
 * {@link ServiceOrderRepository}, que grava o agregado inteiro numa transação. Se duas
 * aberturas para o mesmo veículo chegarem ao mesmo tempo, o índice único parcial
 * {@code uq_service_order_open_vehicle} recusa a segunda (409 na API).
 */
@Component
public class ServiceOrderServiceImpl implements ServiceOrderService {

	private final ServiceOrderRepository serviceOrderRepository;

	public ServiceOrderServiceImpl(ServiceOrderRepository serviceOrderRepository) {
		this.serviceOrderRepository = serviceOrderRepository;
	}

	@Override
	public Optional<ServiceOrder> findServiceOrder(UUID id) {
		return serviceOrderRepository.findById(id);
	}

	@Override
	public boolean hasOpenServiceOrder(UUID vehicleId) {
		return serviceOrderRepository.hasOpenServiceOrder(vehicleId);
	}

	@Override
	public ServiceOrder save(ServiceOrder serviceOrder) {
		return serviceOrderRepository.save(serviceOrder);
	}

}
