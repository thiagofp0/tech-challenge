package com.techchallenge.autorepair.core.domain.entities;

import java.time.Instant;
import java.util.UUID;

import com.techchallenge.autorepair.core.domain.enums.ServiceOrderStatus;
import com.techchallenge.autorepair.core.domain.exceptions.DomainException;
import lombok.EqualsAndHashCode;
import lombok.Getter;

/**
 * Transição de status da OS, entidade interna do agregado {@link ServiceOrder}: uma linha
 * do histórico de status (issue #35), gravada a cada evento "Status da OS alterado para
 * ..." do Event Storming. Só existe dentro da OS e nunca é carregada nem gravada sozinha.
 * <p>
 * Guarda o status anterior, o novo, quando a transição aconteceu e quem executou o comando
 * que a causou. {@code fromStatus} só é nulo na abertura da OS, a passagem para
 * {@code RECEIVED}. {@code changedBy} é o funcionário, referenciado só pelo id; fica nulo
 * quando a mudança vem do cliente (a reprovação do orçamento pelo link do e-mail,
 * ADR-0027). Quando ele pode ser nulo é regra do agregado, que conhece o orçamento.
 * <p>
 * Imutável e sem operações (ADR-0019): o construtor garante que toda instância é válida e
 * que a transição segue o sentido do fluxo, sem voltar nem repetir o status.
 */
@Getter
@EqualsAndHashCode(onlyExplicitlyIncluded = true)
public class ServiceOrderStatusChange {

	@EqualsAndHashCode.Include
	private final UUID id;
	private final ServiceOrderStatus fromStatus;
	private final ServiceOrderStatus toStatus;
	private final Instant changedAt;
	private final UUID changedBy;

	public ServiceOrderStatusChange(UUID id, ServiceOrderStatus fromStatus, ServiceOrderStatus toStatus,
			Instant changedAt, UUID changedBy) {
		if (id == null) {
			throw new DomainException("O identificador da transição de status é obrigatório.");
		}
		this.id = id;
		if (toStatus == null) {
			throw new DomainException("O status novo da transição é obrigatório.");
		}
		this.toStatus = toStatus;
		this.fromStatus = requireFromStatus(fromStatus, toStatus);
		if (changedAt == null) {
			throw new DomainException("A data da transição de status é obrigatória.");
		}
		this.changedAt = changedAt;
		this.changedBy = changedBy;
	}

	/** A primeira linha do histórico: a abertura da OS, que passa a {@code RECEIVED}. */
	public static ServiceOrderStatusChange opening(Instant openedAt, UUID openedBy) {
		return new ServiceOrderStatusChange(UUID.randomUUID(), null, ServiceOrderStatus.RECEIVED, openedAt, openedBy);
	}

	private static ServiceOrderStatus requireFromStatus(ServiceOrderStatus fromStatus, ServiceOrderStatus toStatus) {
		if (toStatus == ServiceOrderStatus.RECEIVED) {
			if (fromStatus != null) {
				throw new DomainException("A passagem para Recebida é a abertura da OS e não tem status anterior.");
			}
			return null;
		}
		if (fromStatus == null) {
			throw new DomainException("O status anterior da transição é obrigatório depois da abertura da OS.");
		}
		if (fromStatus.isAtOrAfter(toStatus)) {
			throw new DomainException("A transição de status deve seguir o sentido do fluxo da OS.");
		}
		return fromStatus;
	}

}
