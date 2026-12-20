package com.techchallenge.autorepair.core.domain.entities;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import com.techchallenge.autorepair.core.domain.enums.QuoteStatus;
import com.techchallenge.autorepair.core.domain.exceptions.DomainException;
import com.techchallenge.autorepair.core.domain.valueobjects.Money;
import lombok.EqualsAndHashCode;
import lombok.Getter;

/**
 * Orçamento da OS, entidade interna do agregado {@link ServiceOrder}: só existe dentro
 * da OS, que tem no máximo um. Por isso a identidade do orçamento é o id da própria OS.
 * <p>
 * É gerado ao fim do diagnóstico, com os totais dos serviços e das peças/insumos da OS
 * (a raiz confere que os totais batem com as linhas), e registra a decisão do cliente
 * (ADR-0010). O total é sempre serviços + peças, por isso é calculado, não informado.
 * <p>
 * Imutável e sem operações (ADR-0019): o construtor garante que toda instância é válida
 * (data da decisão presente exatamente quando o orçamento já foi decidido, e não antes da
 * geração).
 */
@Getter
@EqualsAndHashCode(onlyExplicitlyIncluded = true)
public class Quote {

	@EqualsAndHashCode.Include
	private final UUID serviceOrderId;
	private final Money servicesTotal;
	private final Money partsTotal;
	private final QuoteStatus status;
	private final Instant generatedAt;
	private final Instant decidedAt;

	public Quote(UUID serviceOrderId, Money servicesTotal, Money partsTotal, QuoteStatus status,
			Instant generatedAt, Instant decidedAt) {
		if (serviceOrderId == null) {
			throw new DomainException("A OS do orçamento é obrigatória.");
		}
		this.serviceOrderId = serviceOrderId;
		if (servicesTotal == null) {
			throw new DomainException("O total dos serviços do orçamento é obrigatório.");
		}
		this.servicesTotal = servicesTotal;
		if (partsTotal == null) {
			throw new DomainException("O total das peças/insumos do orçamento é obrigatório.");
		}
		this.partsTotal = partsTotal;
		// Também recusa totais em moedas diferentes
		servicesTotal.plus(partsTotal);
		if (status == null) {
			throw new DomainException("A situação do orçamento é obrigatória.");
		}
		this.status = status;
		if (generatedAt == null) {
			throw new DomainException("A data de geração do orçamento é obrigatória.");
		}
		this.generatedAt = generatedAt;
		this.decidedAt = requireDecidedAt(decidedAt, status, generatedAt);
	}

	/**
	 * Estado inicial na política "Quando o diagnóstico é finalizado o status muda para
	 * Aguardando Aprovação e gera o orçamento": orçamento pendente com a soma dos serviços
	 * (preço × quantidade) e a das peças/insumos (preço × quantidade reservada) da OS.
	 * Cada linha entra com o preço congelado na inclusão na OS, não com o preço atual do
	 * catálogo ou do estoque (ADR-0025).
	 */
	public static Quote generate(UUID serviceOrderId, List<ServiceOrderRepairJob> repairJobs,
			List<ServiceOrderInventoryItem> inventoryItems, Instant generatedAt) {
		if (repairJobs == null || inventoryItems == null) {
			throw new DomainException("O orçamento é gerado a partir dos serviços e das peças/insumos da OS.");
		}
		Money servicesTotal = repairJobs.stream()
			.map(ServiceOrderRepairJob::getTotalPrice)
			.reduce(Money.zero(Money.DEFAULT_CURRENCY), Money::plus);
		Money partsTotal = inventoryItems.stream()
			.map(ServiceOrderInventoryItem::getReservedTotalPrice)
			.reduce(Money.zero(Money.DEFAULT_CURRENCY), Money::plus);
		return new Quote(serviceOrderId, servicesTotal, partsTotal, QuoteStatus.PENDING, generatedAt, null);
	}

	/** Valor total do orçamento: serviços + peças/insumos. */
	public Money getTotalAmount() {
		return servicesTotal.plus(partsTotal);
	}

	/** O cliente já aprovou ou reprovou o orçamento. */
	public boolean isDecided() {
		return status != QuoteStatus.PENDING;
	}

	private static Instant requireDecidedAt(Instant decidedAt, QuoteStatus status, Instant generatedAt) {
		if (status == QuoteStatus.PENDING) {
			if (decidedAt != null) {
				throw new DomainException("Um orçamento pendente não tem data de decisão.");
			}
			return null;
		}
		if (decidedAt == null) {
			throw new DomainException("A data da decisão do orçamento é obrigatória.");
		}
		if (decidedAt.isBefore(generatedAt)) {
			throw new DomainException("A decisão do orçamento não pode ser anterior à sua geração.");
		}
		return decidedAt;
	}

}
