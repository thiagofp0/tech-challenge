package com.techchallenge.autorepair.infrastructure.plugin.services;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import com.techchallenge.autorepair.core.domain.base.query.pagination.Page;
import com.techchallenge.autorepair.core.domain.base.query.pagination.Pagination;
import com.techchallenge.autorepair.core.domain.entities.ServiceOrder;
import com.techchallenge.autorepair.core.domain.enums.ServiceOrderStatus;
import com.techchallenge.autorepair.core.domain.results.AverageExecutionTimeResult;
import com.techchallenge.autorepair.core.domain.results.ServiceOrderSummaryResult;
import com.techchallenge.autorepair.core.domain.valueobjects.Period;
import com.techchallenge.autorepair.core.repositories.ServiceOrderRepository;
import com.techchallenge.autorepair.core.services.ServiceOrderService;
import com.techchallenge.autorepair.infrastructure.plugin.security.QuoteDecisionTokens;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * Operações técnicas da ordem de serviço (ADR-0016). A OS vai ao
 * {@link ServiceOrderRepository}, que grava o agregado inteiro numa transação. Se duas
 * aberturas para o mesmo veículo chegarem ao mesmo tempo, o índice único parcial
 * {@code uq_service_order_open_vehicle} recusa a segunda (409 na API).
 * <p>
 * O token de decisão do orçamento nunca é gravado: a busca pela OS calcula o hash dele
 * com o {@link QuoteDecisionTokens}, o mesmo que gerou o hash no envio do e-mail
 * (ADR-0026).
 */
@Component
@RequiredArgsConstructor
public class ServiceOrderServiceImpl implements ServiceOrderService {

	private final ServiceOrderRepository serviceOrderRepository;
	private final QuoteDecisionTokens quoteDecisionTokens;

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

	@Override
	public Optional<UUID> findServiceOrderIdByQuoteDecisionToken(String decisionToken) {
		return serviceOrderRepository.findIdByQuoteDecisionTokenHash(quoteDecisionTokens.hash(decisionToken));
	}

	@Override
	public Page<ServiceOrderSummaryResult> search(Set<ServiceOrderStatus> statuses, UUID customerId, UUID vehicleId,
			Pagination pagination) {
		return serviceOrderRepository.search(statuses, customerId, vehicleId, pagination);
	}

	@Override
	public List<ServiceOrder> findServiceOrdersOfCustomerVehicle(UUID customerId, UUID vehicleId) {
		return serviceOrderRepository.findByCustomerAndVehicle(customerId, vehicleId);
	}

	@Override
	public AverageExecutionTimeResult calculateAverageExecutionTime(Period period) {
		return serviceOrderRepository.calculateAverageExecutionTime(period);
	}

}
