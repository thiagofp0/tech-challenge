package com.techchallenge.autorepair.core.repositories;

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
 * Port de persistência do agregado {@link ServiceOrder}. Carrega e grava a OS inteira,
 * com os serviços, as peças/insumos e o orçamento: as entidades internas nunca são lidas
 * nem gravadas sozinhas (ADR-0003). A implementação fica em
 * {@code infrastructure/plugin/repositories}.
 */
public interface ServiceOrderRepository {

	Optional<ServiceOrder> findById(UUID id);

	/** O veículo tem alguma OS em aberto, isto é, com status diferente de {@code DELIVERED}. */
	boolean hasOpenServiceOrder(UUID vehicleId);

	/**
	 * Grava a OS inteira: insere se ela ainda não tem versão, senão atualiza conferindo a
	 * versão lida (lock otimista). Devolve a OS com a versão nova.
	 */
	ServiceOrder save(ServiceOrder serviceOrder);

	/**
	 * Grava o hash do token de decisão do orçamento da OS (ADR-0010, ADR-0026). O token é
	 * uma credencial do cliente, como uma senha: o domínio não o carrega, e só o hash fica
	 * gravado, junto do orçamento. Substitui um hash anterior.
	 *
	 * @throws IllegalStateException se a OS ainda não tem orçamento
	 */
	void saveQuoteDecisionTokenHash(UUID serviceOrderId, String tokenHash);

	/**
	 * Id da OS cujo orçamento tem este hash de token de decisão, se houver. O hash continua
	 * gravado depois da decisão, para o link usado mostrar que o orçamento já foi decidido.
	 */
	Optional<UUID> findIdByQuoteDecisionTokenHash(String tokenHash);

	/**
	 * Página da "Listagem de OS" (issue #36), uma projeção que não carrega o agregado. Os
	 * filtros são opcionais: status vazio traz todos, e cliente ou veículo nulo não
	 * filtra. A ordem é a de abertura, das mais antigas para as mais recentes, e depois o
	 * id, para a mesma página trazer as mesmas OS (ADR-0018).
	 */
	Page<ServiceOrderSummaryResult> search(Set<ServiceOrderStatus> statuses, UUID customerId, UUID vehicleId,
			Pagination pagination);

	/**
	 * As OS do veículo atendidas para o cliente, inteiras, das mais recentes para as mais
	 * antigas ("Consulta de Status", ADR-0007, issue #37).
	 */
	List<ServiceOrder> findByCustomerAndVehicle(UUID customerId, UUID vehicleId);

	/**
	 * Tempo médio de execução (tempo corrido, do início ao fim) das OS cuja execução terminou
	 * no período, com a quantidade de OS. Uma projeção que não carrega o agregado: usa as
	 * datas de marco da OS, iguais às do histórico de status (ADR-0030, issue #46).
	 */
	AverageExecutionTimeResult calculateAverageExecutionTime(Period period);

}
