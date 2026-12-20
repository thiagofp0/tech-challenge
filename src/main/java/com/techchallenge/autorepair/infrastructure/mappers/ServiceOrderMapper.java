package com.techchallenge.autorepair.infrastructure.mappers;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;

import com.techchallenge.autorepair.core.domain.entities.Quote;
import com.techchallenge.autorepair.core.domain.entities.ServiceOrder;
import com.techchallenge.autorepair.core.domain.entities.ServiceOrderInventoryItem;
import com.techchallenge.autorepair.core.domain.entities.ServiceOrderRepairJob;
import com.techchallenge.autorepair.core.domain.valueobjects.Money;
import com.techchallenge.autorepair.core.domain.valueobjects.Quantity;
import com.techchallenge.autorepair.infrastructure.dto.database.QuoteDbModel;
import com.techchallenge.autorepair.infrastructure.dto.database.ServiceOrderDbModel;
import com.techchallenge.autorepair.infrastructure.dto.database.ServiceOrderInventoryItemDbModel;
import com.techchallenge.autorepair.infrastructure.dto.database.ServiceOrderRepairJobDbModel;

/**
 * Conversões da ordem de serviço: as linhas de {@code service_order},
 * {@code service_order_service}, {@code service_order_inventory_item} e {@code quote}
 * viram o agregado {@link ServiceOrder}, que valida o estado inteiro ao ser construído.
 * As datas são {@link Instant} no domínio e {@code TIMESTAMPTZ} (em UTC) no banco; os
 * valores são sempre em reais por enquanto (ADR-0015).
 */
public final class ServiceOrderMapper {

	private ServiceOrderMapper() {
	}

	public static ServiceOrder toDomain(ServiceOrderDbModel row, List<ServiceOrderRepairJobDbModel> repairJobs,
			List<ServiceOrderInventoryItemDbModel> inventoryItems, QuoteDbModel quote) {
		return new ServiceOrder(row.id(), row.customerId(), row.vehicleId(), row.mechanicId(), row.status(),
				row.notes(), toInstant(row.openedAt()), toInstant(row.diagnosisStartedAt()),
				toInstant(row.diagnosisFinishedAt()), toInstant(row.executionStartedAt()),
				toInstant(row.executionFinishedAt()), toInstant(row.finishedAt()), toInstant(row.deliveredAt()),
				repairJobs.stream().map(ServiceOrderMapper::toDomain).toList(),
				inventoryItems.stream().map(ServiceOrderMapper::toDomain).toList(),
				quote == null ? null : toDomain(quote), row.version());
	}

	public static ServiceOrderRepairJob toDomain(ServiceOrderRepairJobDbModel row) {
		return new ServiceOrderRepairJob(row.id(), row.repairJobId(), row.serviceName(), Money.of(row.unitPrice()),
				row.quantity(), row.requestedByCustomer(), toInstant(row.addedAt()));
	}

	public static ServiceOrderInventoryItem toDomain(ServiceOrderInventoryItemDbModel row) {
		return new ServiceOrderInventoryItem(row.id(), row.inventoryItemId(), row.itemName(),
				Money.of(row.unitPrice()), Quantity.of(row.reservedQuantity()),
				row.usedQuantity() == null ? null : Quantity.of(row.usedQuantity()), row.usageStatus(),
				toInstant(row.addedAt()), toInstant(row.resolvedAt()));
	}

	public static Quote toDomain(QuoteDbModel row) {
		return new Quote(row.serviceOrderId(), Money.of(row.servicesTotal()), Money.of(row.partsTotal()),
				row.status(), toInstant(row.generatedAt()), toInstant(row.decidedAt()));
	}

	/** Data do domínio como parâmetro de uma coluna {@code TIMESTAMPTZ}, em UTC. */
	public static OffsetDateTime toTimestamp(Instant instant) {
		return instant == null ? null : instant.atOffset(ZoneOffset.UTC);
	}

	private static Instant toInstant(OffsetDateTime timestamp) {
		return timestamp == null ? null : timestamp.toInstant();
	}

}
