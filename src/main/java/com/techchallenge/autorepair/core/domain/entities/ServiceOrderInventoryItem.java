package com.techchallenge.autorepair.core.domain.entities;

import java.time.Instant;
import java.util.UUID;

import com.techchallenge.autorepair.core.domain.enums.InventoryItemUsageStatus;
import com.techchallenge.autorepair.core.domain.exceptions.DomainException;
import com.techchallenge.autorepair.core.domain.valueobjects.Money;
import com.techchallenge.autorepair.core.domain.valueobjects.Quantity;
import lombok.EqualsAndHashCode;
import lombok.Getter;

/**
 * Peça ou insumo incluído na OS, entidade interna do agregado {@link ServiceOrder}: só
 * existe dentro da OS e nunca é carregado nem gravado sozinho.
 * <p>
 * Aponta para o {@link InventoryItem} só pelo id e guarda uma cópia do nome e do preço
 * do momento da reserva. Adicionar o item à OS apenas o reserva (ADR-0009); na execução,
 * o item é utilizado ({@link InventoryItemUsageStatus#USED}, com a quantidade usada) ou
 * tem a reserva abdicada ({@link InventoryItemUsageStatus#RELEASED}).
 * <p>
 * Imutável e sem operações (ADR-0019): o construtor garante que toda instância é válida
 * (quantidade reservada maior que zero; quantidade usada só quando utilizado, maior que
 * zero e no máximo a reservada; data de resolução só depois da reserva).
 */
@Getter
@EqualsAndHashCode(onlyExplicitlyIncluded = true)
public class ServiceOrderInventoryItem {

	@EqualsAndHashCode.Include
	private final UUID id;
	private final UUID inventoryItemId;
	private final String name;
	private final Money unitPrice;
	private final Quantity reservedQuantity;
	private final Quantity usedQuantity;
	private final InventoryItemUsageStatus usageStatus;
	private final Instant addedAt;
	private final Instant resolvedAt;

	public ServiceOrderInventoryItem(UUID id, UUID inventoryItemId, String name, Money unitPrice,
			Quantity reservedQuantity, Quantity usedQuantity, InventoryItemUsageStatus usageStatus, Instant addedAt,
			Instant resolvedAt) {
		if (id == null) {
			throw new DomainException("O identificador da peça/insumo na OS é obrigatório.");
		}
		this.id = id;
		if (inventoryItemId == null) {
			throw new DomainException("A peça/insumo do estoque incluída na OS é obrigatória.");
		}
		this.inventoryItemId = inventoryItemId;
		this.name = requireName(name);
		if (unitPrice == null) {
			throw new DomainException("O preço da peça/insumo na OS é obrigatório.");
		}
		this.unitPrice = unitPrice;
		if (reservedQuantity == null || reservedQuantity.isZero()) {
			throw new DomainException("A quantidade reservada para a OS deve ser maior que zero.");
		}
		this.reservedQuantity = reservedQuantity;
		if (usageStatus == null) {
			throw new DomainException("A situação da peça/insumo na OS é obrigatória.");
		}
		this.usageStatus = usageStatus;
		if (addedAt == null) {
			throw new DomainException("A data de inclusão da peça/insumo na OS é obrigatória.");
		}
		this.addedAt = addedAt;
		this.usedQuantity = requireUsedQuantity(usedQuantity, usageStatus, reservedQuantity);
		this.resolvedAt = requireResolvedAt(resolvedAt, usageStatus, addedAt);
	}

	/** Valor da peça/insumo no orçamento: preço × quantidade reservada. */
	public Money getReservedTotalPrice() {
		return unitPrice.times(reservedQuantity.value());
	}

	/** A peça/insumo ainda aguarda a decisão de uso. */
	public boolean isReserved() {
		return usageStatus == InventoryItemUsageStatus.RESERVED;
	}

	private static Quantity requireUsedQuantity(Quantity usedQuantity, InventoryItemUsageStatus usageStatus,
			Quantity reservedQuantity) {
		if (usageStatus != InventoryItemUsageStatus.USED) {
			if (usedQuantity != null) {
				throw new DomainException("Só uma peça/insumo utilizada na OS tem quantidade usada.");
			}
			return null;
		}
		if (usedQuantity == null || usedQuantity.isZero()) {
			throw new DomainException("A quantidade usada da peça/insumo deve ser maior que zero.");
		}
		if (reservedQuantity.isLessThan(usedQuantity)) {
			throw new DomainException("A quantidade usada não pode ser maior que a quantidade reservada para a OS.");
		}
		return usedQuantity;
	}

	private static Instant requireResolvedAt(Instant resolvedAt, InventoryItemUsageStatus usageStatus,
			Instant addedAt) {
		if (usageStatus == InventoryItemUsageStatus.RESERVED) {
			if (resolvedAt != null) {
				throw new DomainException("Uma peça/insumo ainda reservada não tem data de utilização ou liberação.");
			}
			return null;
		}
		if (resolvedAt == null) {
			throw new DomainException("A data de utilização ou liberação da peça/insumo é obrigatória.");
		}
		if (resolvedAt.isBefore(addedAt)) {
			throw new DomainException(
					"A data de utilização ou liberação da peça/insumo não pode ser anterior à sua inclusão na OS.");
		}
		return resolvedAt;
	}

	private static String requireName(String name) {
		String trimmed = name == null ? "" : name.strip();
		if (trimmed.isEmpty()) {
			throw new DomainException("O nome da peça/insumo na OS é obrigatório.");
		}
		if (trimmed.length() > InventoryItem.NAME_MAX_LENGTH) {
			throw new DomainException("O nome da peça/insumo na OS deve ter no máximo "
					+ InventoryItem.NAME_MAX_LENGTH + " caracteres.");
		}
		return trimmed;
	}

}
