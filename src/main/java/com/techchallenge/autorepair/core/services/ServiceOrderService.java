package com.techchallenge.autorepair.core.services;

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

/**
 * Ponte entre o core e a infraestrutura para a ordem de serviço (ADR-0016). A
 * Application de cada fase da OS (ADR-0032) decide as regras e chama este serviço para
 * buscar os dados de que elas precisam e para gravar o resultado, sem saber como isso é
 * feito: isso fica no {@code ServiceOrderServiceImpl}, em {@code infrastructure}. O cliente e o
 * veículo são outros agregados, consultados pelo {@link CustomerService} e pelo
 * {@link VehicleService}.
 */
public interface ServiceOrderService {

	/** A OS inteira, com os serviços, as peças/insumos e o orçamento, se existir. */
	Optional<ServiceOrder> findServiceOrder(UUID id);

	/** O veículo tem alguma OS em aberto, isto é, ainda não entregue. */
	boolean hasOpenServiceOrder(UUID vehicleId);

	/** Grava a OS inteira, nova ou alterada, e devolve a OS com a versão nova. */
	ServiceOrder save(ServiceOrder serviceOrder);

	/**
	 * Id da OS cujo orçamento foi enviado com este token de decisão, se houver (ADR-0026).
	 * Como o token é guardado como uma senha, a busca é feita pelo hash dele.
	 */
	Optional<UUID> findServiceOrderIdByQuoteDecisionToken(String decisionToken);

	/**
	 * Página da "Listagem de OS" (issue #36), com filtros opcionais (status vazio traz
	 * todos; cliente ou veículo nulo não filtra), das mais antigas para as mais recentes.
	 */
	Page<ServiceOrderSummaryResult> search(Set<ServiceOrderStatus> statuses, UUID customerId, UUID vehicleId,
			Pagination pagination);

	/**
	 * As OS do veículo atendidas para o cliente, das mais recentes para as mais antigas
	 * ("Consulta de Status", ADR-0007, issue #37).
	 */
	List<ServiceOrder> findServiceOrdersOfCustomerVehicle(UUID customerId, UUID vehicleId);

	/**
	 * Tempo médio de execução das OS cuja execução terminou no período, com a quantidade de
	 * OS (issue #46).
	 */
	AverageExecutionTimeResult calculateAverageExecutionTime(Period period);

}
