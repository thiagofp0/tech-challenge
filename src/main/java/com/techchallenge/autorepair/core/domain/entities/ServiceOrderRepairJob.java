package com.techchallenge.autorepair.core.domain.entities;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import com.techchallenge.autorepair.core.domain.exceptions.DomainException;
import com.techchallenge.autorepair.core.domain.valueobjects.Money;
import lombok.EqualsAndHashCode;
import lombok.Getter;

/**
 * Serviço do catálogo incluído na OS, entidade interna do agregado {@link ServiceOrder}:
 * só existe dentro da OS e nunca é carregado nem gravado sozinho.
 * <p>
 * Aponta para o {@link RepairJob} só pelo id e guarda uma cópia do nome e do preço do
 * momento em que foi adicionado: mudar o preço de tabela vale só para as próximas OS.
 * {@code requestedByCustomer} distingue o <b>serviço solicitado</b> pelo cliente do
 * <b>serviço não solicitado</b>, que o mecânico encontrou como necessário.
 * <p>
 * Imutável e sem operações (ADR-0019): o construtor garante que toda instância é válida.
 */
@Getter
@EqualsAndHashCode(onlyExplicitlyIncluded = true)
public class ServiceOrderRepairJob {

	@EqualsAndHashCode.Include
	private final UUID id;
	private final UUID repairJobId;
	private final String name;
	private final Money unitPrice;
	private final int quantity;
	private final boolean requestedByCustomer;
	private final Instant addedAt;

	public ServiceOrderRepairJob(UUID id, UUID repairJobId, String name, Money unitPrice, int quantity,
			boolean requestedByCustomer, Instant addedAt) {
		if (id == null) {
			throw new DomainException("O identificador do serviço na OS é obrigatório.");
		}
		this.id = id;
		if (repairJobId == null) {
			throw new DomainException("O serviço do catálogo incluído na OS é obrigatório.");
		}
		this.repairJobId = repairJobId;
		this.name = requireName(name);
		if (unitPrice == null) {
			throw new DomainException("O preço do serviço na OS é obrigatório.");
		}
		this.unitPrice = unitPrice;
		if (quantity <= 0) {
			throw new DomainException("A quantidade do serviço na OS deve ser maior que zero.");
		}
		this.quantity = quantity;
		this.requestedByCustomer = requestedByCustomer;
		if (addedAt == null) {
			throw new DomainException("A data de inclusão do serviço na OS é obrigatória.");
		}
		this.addedAt = addedAt;
	}

	/** Valor do serviço no orçamento: preço × quantidade. */
	public Money getTotalPrice() {
		return unitPrice.times(BigDecimal.valueOf(quantity));
	}

	private static String requireName(String name) {
		String trimmed = name == null ? "" : name.strip();
		if (trimmed.isEmpty()) {
			throw new DomainException("O nome do serviço na OS é obrigatório.");
		}
		if (trimmed.length() > RepairJob.NAME_MAX_LENGTH) {
			throw new DomainException(
					"O nome do serviço na OS deve ter no máximo " + RepairJob.NAME_MAX_LENGTH + " caracteres.");
		}
		return trimmed;
	}

}
