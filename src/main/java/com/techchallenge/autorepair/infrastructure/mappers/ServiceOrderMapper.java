package com.techchallenge.autorepair.infrastructure.mappers;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;

import com.techchallenge.autorepair.core.domain.commands.serviceorder.OpenServiceOrderCommand;
import com.techchallenge.autorepair.core.domain.entities.Quote;
import com.techchallenge.autorepair.core.domain.entities.ServiceOrder;
import com.techchallenge.autorepair.core.domain.entities.ServiceOrderInventoryItem;
import com.techchallenge.autorepair.core.domain.entities.ServiceOrderRepairJob;
import com.techchallenge.autorepair.core.domain.valueobjects.CustomerDocument;
import com.techchallenge.autorepair.core.domain.valueobjects.LicensePlate;
import com.techchallenge.autorepair.core.domain.valueobjects.Money;
import com.techchallenge.autorepair.core.domain.valueobjects.Quantity;
import com.techchallenge.autorepair.infrastructure.dto.api.requestmodel.OpenServiceOrderRequest;
import com.techchallenge.autorepair.infrastructure.dto.api.responsemodel.ServiceOrderResponse;
import com.techchallenge.autorepair.infrastructure.dto.database.QuoteDbModel;
import com.techchallenge.autorepair.infrastructure.dto.database.ServiceOrderDbModel;
import com.techchallenge.autorepair.infrastructure.dto.database.ServiceOrderInventoryItemDbModel;
import com.techchallenge.autorepair.infrastructure.dto.database.ServiceOrderRepairJobDbModel;

/**
 * Conversões da ordem de serviço: o pedido de abertura vira o comando do core, a OS vira
 * a resposta da API, e as linhas de {@code service_order},
 * {@code service_order_service}, {@code service_order_inventory_item} e {@code quote}
 * viram o agregado {@link ServiceOrder}, que valida o estado inteiro ao ser construído.
 * As datas são {@link Instant} no domínio e {@code TIMESTAMPTZ} (em UTC) no banco; os
 * valores são sempre em reais por enquanto (ADR-0015).
 */
public final class ServiceOrderMapper {

	private ServiceOrderMapper() {
	}

	/** Converte o pedido no comando; o documento e a placa são validados pelos value objects. */
	public static OpenServiceOrderCommand toOpenCommand(OpenServiceOrderRequest request) {
		return new OpenServiceOrderCommand(CustomerDocument.of(request.documentType(), request.documentNumber()),
				LicensePlate.of(request.licensePlate()), request.notes());
	}

	public static ServiceOrderResponse toResponse(ServiceOrder order) {
		return new ServiceOrderResponse(order.getId(), order.getCustomerId(), order.getVehicleId(), order.getStatus(),
				order.getNotes(), order.getOpenedAt());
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
