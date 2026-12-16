package com.techchallenge.autorepair.core.domain.entities;

import java.util.UUID;

import com.techchallenge.autorepair.core.domain.enums.InventoryItemType;
import com.techchallenge.autorepair.core.domain.enums.UnitOfMeasure;
import com.techchallenge.autorepair.core.domain.exceptions.DomainException;
import com.techchallenge.autorepair.core.domain.valueobjects.Money;
import com.techchallenge.autorepair.core.domain.valueobjects.Quantity;
import lombok.EqualsAndHashCode;
import lombok.Getter;

/**
 * Peça ou insumo em estoque, raiz do agregado {@code InventoryItem} (fluxo 3 do Event
 * Storming, ADR-0009).
 * <p>
 * Mantém duas quantidades, na unidade de medida do item: <b>em mãos</b> (o que existe
 * fisicamente) e <b>reservada</b> (o que está comprometido com OS em andamento). A
 * <b>disponível</b> é calculada: em mãos − reservada.
 * <p>
 * Imutável e sem operações (ADR-0019): o construtor garante que toda instância é
 * válida (dados obrigatórios, reservada ≤ em mãos, quantidades inteiras para itens
 * controlados por {@link UnitOfMeasure#UNIT}). As regras de transição (entrada de
 * estoque, edição, exclusão) ficam na {@code InventoryItemApplication}, que cria uma
 * nova instância com o estado resultante; o construtor a revalida.
 * <p>
 * {@code version} é o controle de concorrência do agregado (lock otimista, ADR-0009):
 * nulo num item recém-cadastrado, preenchido quando o item vem do armazenamento.
 */
@Getter
@EqualsAndHashCode(onlyExplicitlyIncluded = true)
public class InventoryItem {

	public static final int NAME_MAX_LENGTH = 120;

	@EqualsAndHashCode.Include
	private final UUID id;
	private final String name;
	private final String description;
	private final InventoryItemType type;
	private final UnitOfMeasure unitOfMeasure;
	private final Money unitPrice;
	private final Quantity onHandQuantity;
	private final Quantity reservedQuantity;
	private final Long version;

	public InventoryItem(UUID id, String name, String description, InventoryItemType type,
			UnitOfMeasure unitOfMeasure, Money unitPrice, Quantity onHandQuantity, Quantity reservedQuantity,
			Long version) {
		if (id == null) {
			throw new DomainException("O identificador da peça/insumo é obrigatório.");
		}
		this.id = id;
		this.name = requireName(name);
		this.description = description == null || description.isBlank() ? null : description.strip();
		if (type == null) {
			throw new DomainException("O tipo da peça/insumo é obrigatório.");
		}
		this.type = type;
		if (unitOfMeasure == null) {
			throw new DomainException("A unidade de medida da peça/insumo é obrigatória.");
		}
		this.unitOfMeasure = unitOfMeasure;
		if (unitPrice == null) {
			throw new DomainException("O preço unitário da peça/insumo é obrigatório.");
		}
		this.unitPrice = unitPrice;
		if (onHandQuantity == null) {
			throw new DomainException("A quantidade em mãos é obrigatória.");
		}
		if (reservedQuantity == null) {
			throw new DomainException("A quantidade reservada é obrigatória.");
		}
		if (onHandQuantity.isLessThan(reservedQuantity)) {
			throw new DomainException("A quantidade reservada não pode ser maior que a quantidade em mãos.");
		}
		if (!unitOfMeasure.accepts(onHandQuantity) || !unitOfMeasure.accepts(reservedQuantity)) {
			throw new DomainException(UnitOfMeasure.WHOLE_QUANTITIES_ONLY_MESSAGE);
		}
		this.onHandQuantity = onHandQuantity;
		this.reservedQuantity = reservedQuantity;
		this.version = version;
	}

	/**
	 * Estado inicial de um item no comando "Cadastrar nova peça/insumo": id novo, sem
	 * estoque (as unidades entram depois, pela entrada de estoque) e ainda sem versão.
	 */
	public static InventoryItem register(String name, String description, InventoryItemType type,
			UnitOfMeasure unitOfMeasure, Money unitPrice) {
		return new InventoryItem(UUID.randomUUID(), name, description, type, unitOfMeasure, unitPrice,
				Quantity.zero(), Quantity.zero(), null);
	}

	/** Quantidade que ainda pode ser reservada: em mãos − reservada. */
	public Quantity getAvailableQuantity() {
		return onHandQuantity.minus(reservedQuantity);
	}

	/** Há quantidade comprometida com alguma OS. */
	public boolean hasReservations() {
		return !reservedQuantity.isZero();
	}

	/**
	 * Há saldo do item, em mãos ou reservado. Basta olhar a quantidade em mãos: a
	 * reservada nunca passa dela, então sem quantidade em mãos também não há reserva.
	 */
	public boolean hasStock() {
		return !onHandQuantity.isZero();
	}

	private static String requireName(String name) {
		String trimmed = name == null ? "" : name.strip();
		if (trimmed.isEmpty()) {
			throw new DomainException("O nome da peça/insumo é obrigatório.");
		}
		if (trimmed.length() > NAME_MAX_LENGTH) {
			throw new DomainException("O nome da peça/insumo deve ter no máximo " + NAME_MAX_LENGTH + " caracteres.");
		}
		return trimmed;
	}

}
