package com.techchallenge.autorepair.core.repositories;

import java.util.Optional;
import java.util.UUID;

import com.techchallenge.autorepair.core.domain.entities.ServiceOrder;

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

}
