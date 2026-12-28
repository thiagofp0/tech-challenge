package com.techchallenge.autorepair.infrastructure.mappers;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import com.techchallenge.autorepair.core.domain.base.query.pagination.Pagination;
import com.techchallenge.autorepair.core.domain.commands.serviceorder.AddInventoryItemCommand;
import com.techchallenge.autorepair.core.domain.commands.serviceorder.AddRequestedRepairJobCommand;
import com.techchallenge.autorepair.core.domain.commands.serviceorder.AddUnrequestedRepairJobCommand;
import com.techchallenge.autorepair.core.domain.commands.serviceorder.CalculateAverageExecutionTimeCommand;
import com.techchallenge.autorepair.core.domain.commands.serviceorder.CheckServiceOrderStatusCommand;
import com.techchallenge.autorepair.core.domain.commands.serviceorder.DeliverVehicleCommand;
import com.techchallenge.autorepair.core.domain.commands.serviceorder.FinishDiagnosisCommand;
import com.techchallenge.autorepair.core.domain.commands.serviceorder.FinishExecutionCommand;
import com.techchallenge.autorepair.core.domain.commands.serviceorder.OpenServiceOrderCommand;
import com.techchallenge.autorepair.core.domain.commands.serviceorder.ReleaseInventoryItemReservationCommand;
import com.techchallenge.autorepair.core.domain.commands.serviceorder.SearchServiceOrdersCommand;
import com.techchallenge.autorepair.core.domain.commands.serviceorder.StartExecutionCommand;
import com.techchallenge.autorepair.core.domain.commands.serviceorder.UseInventoryItemCommand;
import com.techchallenge.autorepair.core.domain.commands.serviceorder.ViewServiceOrderDetailsCommand;
import com.techchallenge.autorepair.core.domain.entities.Quote;
import com.techchallenge.autorepair.core.domain.entities.ServiceOrder;
import com.techchallenge.autorepair.core.domain.entities.ServiceOrderInventoryItem;
import com.techchallenge.autorepair.core.domain.entities.ServiceOrderRepairJob;
import com.techchallenge.autorepair.core.domain.entities.ServiceOrderStatusChange;
import com.techchallenge.autorepair.core.domain.enums.ServiceOrderStatus;
import com.techchallenge.autorepair.core.domain.results.AverageExecutionTimeResult;
import com.techchallenge.autorepair.core.domain.results.FinishDiagnosisResult;
import com.techchallenge.autorepair.core.domain.results.FinishExecutionResult;
import com.techchallenge.autorepair.core.domain.results.ServiceOrderSummaryResult;
import com.techchallenge.autorepair.core.domain.valueobjects.CustomerDocument;
import com.techchallenge.autorepair.core.domain.valueobjects.LicensePlate;
import com.techchallenge.autorepair.core.domain.valueobjects.Money;
import com.techchallenge.autorepair.core.domain.valueobjects.Period;
import com.techchallenge.autorepair.core.domain.valueobjects.Quantity;
import com.techchallenge.autorepair.infrastructure.dto.api.requestmodel.AddInventoryItemRequestModel;
import com.techchallenge.autorepair.infrastructure.dto.api.requestmodel.AddRepairJobRequestModel;
import com.techchallenge.autorepair.infrastructure.dto.api.requestmodel.OpenServiceOrderRequestModel;
import com.techchallenge.autorepair.infrastructure.dto.api.requestmodel.ServiceOrderStatusQueryRequestModel;
import com.techchallenge.autorepair.infrastructure.dto.api.requestmodel.UseInventoryItemRequestModel;
import com.techchallenge.autorepair.infrastructure.dto.api.responsemodel.AverageExecutionTimeResponseModel;
import com.techchallenge.autorepair.infrastructure.dto.api.responsemodel.FinishDiagnosisResponseModel;
import com.techchallenge.autorepair.infrastructure.dto.api.responsemodel.FinishExecutionResponseModel;
import com.techchallenge.autorepair.infrastructure.dto.api.responsemodel.MoneyResponseModel;
import com.techchallenge.autorepair.infrastructure.dto.api.responsemodel.QuoteResponseModel;
import com.techchallenge.autorepair.infrastructure.dto.api.responsemodel.ServiceOrderInventoryItemResponseModel;
import com.techchallenge.autorepair.infrastructure.dto.api.responsemodel.ServiceOrderRepairJobResponseModel;
import com.techchallenge.autorepair.infrastructure.dto.api.responsemodel.ServiceOrderResponseModel;
import com.techchallenge.autorepair.infrastructure.dto.api.responsemodel.ServiceOrderStatusChangeResponseModel;
import com.techchallenge.autorepair.infrastructure.dto.api.responsemodel.ServiceOrderSummaryResponseModel;
import com.techchallenge.autorepair.infrastructure.dto.api.responsemodel.ServiceOrderTrackingResponseModel;
import com.techchallenge.autorepair.infrastructure.dto.api.responsemodel.ServiceOrderTrackingStatusChangeResponseModel;
import com.techchallenge.autorepair.infrastructure.dto.database.AverageExecutionTimeDbModel;
import com.techchallenge.autorepair.infrastructure.dto.database.QuoteDbModel;
import com.techchallenge.autorepair.infrastructure.dto.database.ServiceOrderDbModel;
import com.techchallenge.autorepair.infrastructure.dto.database.ServiceOrderInventoryItemDbModel;
import com.techchallenge.autorepair.infrastructure.dto.database.ServiceOrderRepairJobDbModel;
import com.techchallenge.autorepair.infrastructure.dto.database.ServiceOrderStatusChangeDbModel;
import com.techchallenge.autorepair.infrastructure.dto.database.ServiceOrderSummaryDbModel;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;

/**
 * Conversões da ordem de serviço: os pedidos (abertura, inclusão de serviço e de
 * peça/insumo, fim do diagnóstico) viram os comandos do core, a OS (com o orçamento) vira
 * a resposta da API, e as linhas de
 * {@code service_order},
 * {@code service_order_service}, {@code service_order_inventory_item}, {@code quote} e
 * {@code service_order_status_history} viram o agregado {@link ServiceOrder}, que valida o estado inteiro ao ser construído.
 * As datas são {@link Instant} no domínio e {@code TIMESTAMPTZ} (em UTC) no banco; os
 * valores são sempre em reais por enquanto (ADR-0015).
 */
@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class ServiceOrderMapper {

	private static final BigDecimal SECONDS_PER_HOUR = BigDecimal.valueOf(3600);
	private static final int HOURS_SCALE = 2;

	/**
	 * Converte o pedido no comando, com o funcionário que abre a OS; o documento e a placa
	 * são validados pelos value objects.
	 */
	public static OpenServiceOrderCommand toOpenCommand(OpenServiceOrderRequestModel request, UUID employeeId) {
		return new OpenServiceOrderCommand(CustomerDocument.of(request.documentType(), request.documentNumber()),
				LicensePlate.of(request.licensePlate()), request.notes(), employeeId);
	}

	/** Converte o pedido no comando "Adiciona serviço solicitado pelo cliente à OS". */
	public static AddRequestedRepairJobCommand toAddRequestedRepairJobCommand(UUID serviceOrderId,
			AddRepairJobRequestModel request, UUID employeeId) {
		return AddRequestedRepairJobCommand.of(serviceOrderId, request.repairJobId(), request.quantity(), employeeId);
	}

	/** Converte o pedido no comando "Adiciona serviço não solicitado pelo cliente à OS". */
	public static AddUnrequestedRepairJobCommand toAddUnrequestedRepairJobCommand(UUID serviceOrderId,
			AddRepairJobRequestModel request, UUID employeeId) {
		return AddUnrequestedRepairJobCommand.of(serviceOrderId, request.repairJobId(), request.quantity(),
				employeeId);
	}

	/** Converte o pedido no comando "Adiciona peça/insumo à OS"; a quantidade vira o value object. */
	public static AddInventoryItemCommand toAddInventoryItemCommand(UUID serviceOrderId,
			AddInventoryItemRequestModel request, UUID employeeId) {
		return new AddInventoryItemCommand(serviceOrderId, request.inventoryItemId(), Quantity.of(request.quantity()),
				employeeId);
	}

	/** Converte o pedido no comando "Finaliza o diagnóstico no sistema", que não tem corpo. */
	public static FinishDiagnosisCommand toFinishDiagnosisCommand(UUID serviceOrderId, UUID employeeId) {
		return new FinishDiagnosisCommand(serviceOrderId, employeeId);
	}

	public static FinishDiagnosisResponseModel toResponse(FinishDiagnosisResult result) {
		return new FinishDiagnosisResponseModel(toResponse(result.serviceOrder()), result.quoteSentToCustomer());
	}

	/** Converte o pedido no comando "Inicia serviço no sistema", que não tem corpo. */
	public static StartExecutionCommand toStartExecutionCommand(UUID serviceOrderId, UUID employeeId) {
		return new StartExecutionCommand(serviceOrderId, employeeId);
	}

	/** Converte o pedido no comando "Utiliza peça/insumo na OS"; a quantidade vira o value object. */
	public static UseInventoryItemCommand toUseInventoryItemCommand(UUID serviceOrderId, UUID inventoryItemId,
			UseInventoryItemRequestModel request, UUID employeeId) {
		return new UseInventoryItemCommand(serviceOrderId, inventoryItemId, Quantity.of(request.usedQuantity()),
				employeeId);
	}

	/** Converte o pedido no comando "Não utiliza peça/insumo na OS", que não tem corpo. */
	public static ReleaseInventoryItemReservationCommand toReleaseInventoryItemReservationCommand(
			UUID serviceOrderId, UUID inventoryItemId, UUID employeeId) {
		return new ReleaseInventoryItemReservationCommand(serviceOrderId, inventoryItemId, employeeId);
	}

	/** Converte o pedido no comando "Finaliza o serviço no veículo", que não tem corpo. */
	public static FinishExecutionCommand toFinishExecutionCommand(UUID serviceOrderId, UUID employeeId) {
		return new FinishExecutionCommand(serviceOrderId, employeeId);
	}

	/** Converte o pedido no comando "Sinaliza que veículo foi entregue no sistema", que não tem corpo. */
	public static DeliverVehicleCommand toDeliverVehicleCommand(UUID serviceOrderId, UUID employeeId) {
		return new DeliverVehicleCommand(serviceOrderId, employeeId);
	}

	/**
	 * Converte os filtros da listagem no comando de consulta. Os status chegam tipados da
	 * API (um valor desconhecido já é 400) e entram no comando pelo nome, porque nenhum
	 * comando carrega o {@link ServiceOrderStatus} (ADR-0029).
	 */
	public static SearchServiceOrdersCommand toSearchCommand(List<ServiceOrderStatus> statuses, UUID customerId,
			UUID vehicleId, int page, int size) {
		// Um "?status=" em branco chega como null na lista: é filtro não informado.
		Set<String> statusNames = statuses == null ? Set.of()
				: statuses.stream().filter(Objects::nonNull).map(ServiceOrderStatus::name).collect(Collectors.toSet());
		return new SearchServiceOrdersCommand(statusNames, customerId, vehicleId, new Pagination(page, size));
	}

	public static ViewServiceOrderDetailsCommand toViewDetailsCommand(UUID serviceOrderId) {
		return new ViewServiceOrderDetailsCommand(serviceOrderId);
	}

	public static ServiceOrderSummaryResponseModel toResponse(ServiceOrderSummaryResult summary) {
		return new ServiceOrderSummaryResponseModel(summary.id(), summary.status(), summary.customerId(),
				summary.customerName(), summary.vehicleId(), summary.licensePlate().value(), summary.mechanicId(),
				summary.openedAt(), summary.quoteTotalAmount() == null ? null : toResponse(summary.quoteTotalAmount()));
	}

	/** Uma linha da listagem; a placa e o total são revalidados pelos value objects. */
	public static ServiceOrderSummaryResult toDomain(ServiceOrderSummaryDbModel row) {
		return new ServiceOrderSummaryResult(row.id(), row.status(), row.customerId(), row.customerName(),
				row.vehicleId(), LicensePlate.of(row.licensePlate()), row.mechanicId(), toInstant(row.openedAt()),
				row.quoteTotalAmount() == null ? null : Money.of(row.quoteTotalAmount()));
	}

	/** Converte as datas da consulta do tempo médio no comando; o {@link Period} as valida. */
	public static CalculateAverageExecutionTimeCommand toCalculateAverageExecutionTimeCommand(LocalDate startDate,
			LocalDate endDate) {
		return new CalculateAverageExecutionTimeCommand(new Period(startDate, endDate));
	}

	/** A API mostra a média em horas; sem nenhuma OS no período, ela continua nula. */
	public static AverageExecutionTimeResponseModel toResponse(AverageExecutionTimeResult result) {
		return new AverageExecutionTimeResponseModel(
				result.averageExecutionTime() == null ? null : toHours(result.averageExecutionTime()),
				result.serviceOrderCount());
	}

	private static BigDecimal toHours(Duration duration) {
		return BigDecimal.valueOf(duration.toSeconds()).divide(SECONDS_PER_HOUR, HOURS_SCALE, RoundingMode.HALF_UP);
	}

	/** O tempo médio de execução; sem nenhuma OS no período, a média continua nula. */
	public static AverageExecutionTimeResult toDomain(AverageExecutionTimeDbModel row) {
		return new AverageExecutionTimeResult(
				row.averageSeconds() == null ? null : Duration.ofSeconds(row.averageSeconds()), row.serviceOrderCount());
	}

	public static FinishExecutionResponseModel toResponse(FinishExecutionResult result) {
		return new FinishExecutionResponseModel(toResponse(result.serviceOrder()), result.customerNotified());
	}

	public static ServiceOrderResponseModel toResponse(ServiceOrder order) {
		return new ServiceOrderResponseModel(order.getId(), order.getCustomerId(), order.getVehicleId(),
				order.getMechanicId(), order.getStatus(), order.getNotes(), order.getOpenedAt(),
				order.getDiagnosisStartedAt(), order.getDiagnosisFinishedAt(), order.getExecutionStartedAt(),
				order.getExecutionFinishedAt(), order.getFinishedAt(), order.getDeliveredAt(),
				order.getRequestedRepairJobs().stream().map(ServiceOrderMapper::toResponse).toList(),
				order.getUnrequestedRepairJobs().stream().map(ServiceOrderMapper::toResponse).toList(),
				order.getInventoryItems().stream().map(ServiceOrderMapper::toResponse).toList(),
				order.getQuote().map(ServiceOrderMapper::toResponse).orElse(null),
				order.getStatusHistory().stream().map(ServiceOrderMapper::toResponse).toList());
	}

	/** Converte o pedido do cliente no comando "Consulta pelo status da OS realizada na API". */
	public static CheckServiceOrderStatusCommand toCheckStatusCommand(ServiceOrderStatusQueryRequestModel request) {
		return new CheckServiceOrderStatusCommand(
				CustomerDocument.of(request.documentType(), request.documentNumber()),
				LicensePlate.of(request.licensePlate()));
	}

	/**
	 * A OS na visão do cliente (ADR-0007): status, datas, orçamento e histórico, sem ids de
	 * funcionários, relato nem linhas da OS.
	 */
	public static ServiceOrderTrackingResponseModel toTrackingResponse(ServiceOrder order) {
		return new ServiceOrderTrackingResponseModel(order.getId(), order.getStatus(),
				order.getStatus().getDescription(), order.getOpenedAt(), order.getDiagnosisStartedAt(),
				order.getDiagnosisFinishedAt(), order.getExecutionStartedAt(), order.getExecutionFinishedAt(),
				order.getFinishedAt(), order.getDeliveredAt(),
				order.getQuote().map(ServiceOrderMapper::toResponse).orElse(null),
				order.getStatusHistory()
					.stream()
					.map(change -> new ServiceOrderTrackingStatusChangeResponseModel(change.getFromStatus(),
							change.getToStatus(), change.getChangedAt()))
					.toList());
	}

	public static ServiceOrderStatusChangeResponseModel toResponse(ServiceOrderStatusChange change) {
		return new ServiceOrderStatusChangeResponseModel(change.getFromStatus(), change.getToStatus(),
				change.getChangedAt(), change.getChangedBy());
	}

	public static QuoteResponseModel toResponse(Quote quote) {
		return new QuoteResponseModel(toResponse(quote.getServicesTotal()), toResponse(quote.getPartsTotal()),
				toResponse(quote.getTotalAmount()), quote.getStatus(), quote.getGeneratedAt(), quote.getDecidedAt());
	}

	public static ServiceOrderInventoryItemResponseModel toResponse(ServiceOrderInventoryItem item) {
		return new ServiceOrderInventoryItemResponseModel(item.getId(), item.getInventoryItemId(), item.getName(),
				toResponse(item.getUnitPrice()), item.getReservedQuantity().value(),
				item.getUsedQuantity() == null ? null : item.getUsedQuantity().value(), item.getUsageStatus(),
				toResponse(item.getReservedTotalPrice()), item.getAddedAt(), item.getResolvedAt());
	}

	public static ServiceOrderRepairJobResponseModel toResponse(ServiceOrderRepairJob job) {
		return new ServiceOrderRepairJobResponseModel(job.getId(), job.getRepairJobId(), job.getName(),
				toResponse(job.getUnitPrice()), job.getQuantity(), toResponse(job.getTotalPrice()), job.getAddedAt());
	}

	private static MoneyResponseModel toResponse(Money money) {
		return new MoneyResponseModel(money.amount(), money.currency().getCurrencyCode());
	}

	public static ServiceOrder toDomain(ServiceOrderDbModel row, List<ServiceOrderRepairJobDbModel> repairJobs,
			List<ServiceOrderInventoryItemDbModel> inventoryItems, QuoteDbModel quote,
			List<ServiceOrderStatusChangeDbModel> statusHistory) {
		return new ServiceOrder(row.id(), row.customerId(), row.vehicleId(), row.mechanicId(), row.status(),
				row.notes(), toInstant(row.openedAt()), toInstant(row.diagnosisStartedAt()),
				toInstant(row.diagnosisFinishedAt()), toInstant(row.executionStartedAt()),
				toInstant(row.executionFinishedAt()), toInstant(row.finishedAt()), toInstant(row.deliveredAt()),
				repairJobs.stream().map(ServiceOrderMapper::toDomain).toList(),
				inventoryItems.stream().map(ServiceOrderMapper::toDomain).toList(),
				quote == null ? null : toDomain(quote),
				statusHistory.stream().map(ServiceOrderMapper::toDomain).toList(), row.version());
	}

	public static ServiceOrderStatusChange toDomain(ServiceOrderStatusChangeDbModel row) {
		return new ServiceOrderStatusChange(row.id(), row.fromStatus(), row.toStatus(), toInstant(row.changedAt()),
				row.changedBy());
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
