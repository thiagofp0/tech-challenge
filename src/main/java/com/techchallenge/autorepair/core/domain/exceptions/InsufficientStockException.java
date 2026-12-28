package com.techchallenge.autorepair.core.domain.exceptions;

import java.util.UUID;

import com.techchallenge.autorepair.core.domain.valueobjects.Quantity;

/**
 * Falta de estoque (issue #43, ADR-0009): a quantidade pedida para a OS é maior que a
 * disponível do item (em mãos − reservada), então nada é reservado. A mensagem diz o
 * item, a quantidade solicitada e a disponível, ex.: "Estoque insuficiente de "Filtro de
 * óleo": quantidade solicitada 2, disponível 1."
 * <p>
 * É uma regra de negócio violada (422, ADR-0011); a API devolve também o item e as duas
 * quantidades em campos próprios, para o cliente da API não depender do texto.
 */
public class InsufficientStockException extends DomainException {

	private final UUID inventoryItemId;

	private final Quantity requestedQuantity;

	private final Quantity availableQuantity;

	public InsufficientStockException(UUID inventoryItemId, String itemName, Quantity requestedQuantity,
			Quantity availableQuantity) {
		super("Estoque insuficiente de \"" + itemName + "\": quantidade solicitada " + format(requestedQuantity)
				+ ", disponível " + format(availableQuantity) + ".");
		this.inventoryItemId = inventoryItemId;
		this.requestedQuantity = requestedQuantity;
		this.availableQuantity = availableQuantity;
	}

	public UUID getInventoryItemId() {
		return inventoryItemId;
	}

	public Quantity getRequestedQuantity() {
		return requestedQuantity;
	}

	public Quantity getAvailableQuantity() {
		return availableQuantity;
	}

	/** Sem zeros à direita e com vírgula decimal, porque o texto é lido pelo usuário. */
	private static String format(Quantity quantity) {
		return quantity.value().stripTrailingZeros().toPlainString().replace('.', ',');
	}

}
