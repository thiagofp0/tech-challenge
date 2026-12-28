package com.techchallenge.autorepair.core.domain.rules;

import java.time.Instant;
import java.util.Comparator;
import java.util.List;

import com.techchallenge.autorepair.core.domain.base.events.DomainEvent;
import com.techchallenge.autorepair.core.domain.entities.InventoryItem;
import com.techchallenge.autorepair.core.domain.entities.ServiceOrder;
import com.techchallenge.autorepair.core.domain.entities.ServiceOrderInventoryItem;
import com.techchallenge.autorepair.core.domain.enums.InventoryItemUsageStatus;
import com.techchallenge.autorepair.core.domain.events.InventoryItemReservationReleased;
import com.techchallenge.autorepair.core.domain.valueobjects.Quantity;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;

/**
 * A resolução das reservas de peças/insumos da OS (ADR-0009), comum à reprovação do orçamento
 * e à execução (ADR-0033): como ficam as linhas da OS e o item do estoque quando a reserva é
 * usada ou liberada. São funções puras: a Application busca o estoque, confere as regras do
 * comando e grava os dois agregados na mesma transação (ADR-0024).
 */
@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class InventoryReservationRules {

	/**
	 * O item do estoque depois de resolvida a reserva desta linha da OS: sai a reserva inteira
	 * da quantidade reservada e, da quantidade em mãos, só o que foi usado (ADR-0009).
	 */
	public static InventoryItem withoutReservation(InventoryItem item, ServiceOrderInventoryItem line,
			Quantity usedQuantity) {
		return new InventoryItem(item.getId(), item.getName(), item.getDescription(), item.getType(),
				item.getUnitOfMeasure(), item.getUnitPrice(), item.getOnHandQuantity().minus(usedQuantity),
				item.getReservedQuantity().minus(line.getReservedQuantity()), item.getVersion());
	}

	/**
	 * As linhas de peças/insumos da OS com as reservas pendentes liberadas: cada linha ainda
	 * {@code RESERVED} vira {@code RELEASED} agora; as já utilizadas ou liberadas não mudam.
	 */
	public static List<ServiceOrderInventoryItem> releasePendingReservations(ServiceOrder order, Instant now) {
		return order.getInventoryItems()
			.stream()
			.map(line -> line.isReserved() ? resolved(line, InventoryItemUsageStatus.RELEASED, null, now) : line)
			.toList();
	}

	/** A linha com a reserva resolvida agora: utilizada, com a quantidade usada, ou liberada. */
	public static ServiceOrderInventoryItem resolved(ServiceOrderInventoryItem line,
			InventoryItemUsageStatus usageStatus, Quantity usedQuantity, Instant now) {
		return new ServiceOrderInventoryItem(line.getId(), line.getInventoryItemId(), line.getName(),
				line.getUnitPrice(), line.getReservedQuantity(), usedQuantity, usageStatus, line.getAddedAt(), now);
	}

	/**
	 * Os itens do estoque na ordem em que são gravados: sempre pelo id, e não pela ordem das
	 * linhas da OS. Duas OS com as mesmas peças/insumos, resolvidas ao mesmo tempo, gravam o
	 * estoque na mesma sequência: a segunda espera a primeira terminar, em vez de cada uma
	 * esperar um item que a outra já gravou (deadlock, ADR-0024).
	 */
	public static List<InventoryItem> inSavingOrder(List<InventoryItem> stock) {
		return stock.stream().sorted(Comparator.comparing(InventoryItem::getId)).toList();
	}

	/** Um evento de liberação para cada linha que ainda estava reservada na OS. */
	public static List<DomainEvent> reservationsReleased(ServiceOrder order, Instant now) {
		return order.getInventoryItems()
			.stream()
			.filter(ServiceOrderInventoryItem::isReserved)
			.<DomainEvent>map(line -> new InventoryItemReservationReleased(order.getId(), line.getInventoryItemId(),
					line.getReservedQuantity(), now))
			.toList();
	}

}
