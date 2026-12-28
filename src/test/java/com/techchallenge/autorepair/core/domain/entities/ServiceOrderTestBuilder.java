package com.techchallenge.autorepair.core.domain.entities;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import com.techchallenge.autorepair.core.domain.enums.InventoryItemUsageStatus;
import com.techchallenge.autorepair.core.domain.enums.QuoteStatus;
import com.techchallenge.autorepair.core.domain.enums.ServiceOrderStatus;
import com.techchallenge.autorepair.core.domain.valueobjects.Money;
import com.techchallenge.autorepair.core.domain.valueobjects.Quantity;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;

/**
 * Monta, nos testes, uma {@link ServiceOrder} válida em qualquer status, com as datas,
 * os itens e o orçamento coerentes; cada teste muda só o campo que quer verificar. As
 * datas ficam em hora cheia para sobreviver à precisão do banco.
 */
@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class ServiceOrderTestBuilder {

	public static final Instant OPENED_AT = Instant.parse("2026-12-19T10:00:00Z");

	private UUID id = UUID.randomUUID();
	private UUID customerId = UUID.randomUUID();
	private UUID vehicleId = UUID.randomUUID();
	private UUID mechanicId;
	private ServiceOrderStatus status = ServiceOrderStatus.RECEIVED;
	private String notes = "Barulho ao frear";
	private Instant diagnosisStartedAt;
	private Instant diagnosisFinishedAt;
	private Instant executionStartedAt;
	private Instant executionFinishedAt;
	private Instant finishedAt;
	private Instant deliveredAt;
	private List<ServiceOrderRepairJob> repairJobs = new ArrayList<>();
	private List<ServiceOrderInventoryItem> inventoryItems = new ArrayList<>();
	private QuoteStatus quoteStatus;
	private Quote quote;
	private List<ServiceOrderStatusChange> statusHistory;
	/** Se o histórico foi informado, mesmo nulo, em vez do montado a partir dos marcos. */
	private boolean statusHistoryGiven;
	private UUID openedBy = UUID.randomUUID();
	private Long version;

	/** OS válida no status, com o orçamento aprovado quando o status depende da decisão. */
	public static ServiceOrderTestBuilder inStatus(ServiceOrderStatus status) {
		return inStatus(status, QuoteStatus.APPROVED);
	}

	/**
	 * OS válida no status. {@code decision} só vale a partir de {@code FINISHED} (aprovado
	 * ou reprovado); em {@code AWAITING_APPROVAL} o orçamento fica pendente.
	 */
	public static ServiceOrderTestBuilder inStatus(ServiceOrderStatus status, QuoteStatus decision) {
		ServiceOrderTestBuilder builder = new ServiceOrderTestBuilder();
		builder.status = status;
		if (status.isAtOrAfter(ServiceOrderStatus.IN_DIAGNOSIS)) {
			builder.mechanicId = UUID.randomUUID();
			builder.diagnosisStartedAt = at(1);
			builder.repairJobs.add(repairJob(true, "Troca de óleo", "120.00", 1));
			builder.repairJobs.add(repairJob(false, "Alinhamento", "80.00", 2));
			builder.inventoryItems.add(reservedItem("Óleo 5W30", "45.50", "4.5"));
		}
		if (status.isAtOrAfter(ServiceOrderStatus.AWAITING_APPROVAL)) {
			builder.diagnosisFinishedAt = at(2);
			builder.quoteStatus = QuoteStatus.PENDING;
		}
		if (status == ServiceOrderStatus.IN_PROGRESS) {
			builder.quoteStatus = QuoteStatus.APPROVED;
			builder.executionStartedAt = at(4);
		}
		if (status.isAtOrAfter(ServiceOrderStatus.FINISHED)) {
			builder.quoteStatus = decision;
			if (decision == QuoteStatus.APPROVED) {
				builder.executionStartedAt = at(4);
				builder.executionFinishedAt = at(5);
				builder.inventoryItems = new ArrayList<>(
						builder.inventoryItems.stream().map(ServiceOrderTestBuilder::usedItem).toList());
			}
			else {
				builder.inventoryItems = new ArrayList<>(
						builder.inventoryItems.stream().map(ServiceOrderTestBuilder::releasedItem).toList());
			}
			builder.finishedAt = at(6);
		}
		if (status == ServiceOrderStatus.DELIVERED) {
			builder.deliveredAt = at(7);
		}
		return builder;
	}

	public static Instant at(int hoursAfterOpening) {
		return OPENED_AT.plus(Duration.ofHours(hoursAfterOpening));
	}

	public static ServiceOrderRepairJob repairJob(boolean requestedByCustomer, String name, String price,
			int quantity) {
		return new ServiceOrderRepairJob(UUID.randomUUID(), UUID.randomUUID(), name, Money.of(new BigDecimal(price)),
				quantity, requestedByCustomer, at(1));
	}

	public static ServiceOrderInventoryItem reservedItem(String name, String price, String quantity) {
		return new ServiceOrderInventoryItem(UUID.randomUUID(), UUID.randomUUID(), name,
				Money.of(new BigDecimal(price)), Quantity.of(new BigDecimal(quantity)), null,
				InventoryItemUsageStatus.RESERVED, at(1), null);
	}

	public static ServiceOrderInventoryItem usedItem(ServiceOrderInventoryItem item) {
		return new ServiceOrderInventoryItem(item.getId(), item.getInventoryItemId(), item.getName(),
				item.getUnitPrice(), item.getReservedQuantity(), item.getReservedQuantity(),
				InventoryItemUsageStatus.USED, item.getAddedAt(), at(5));
	}

	public static ServiceOrderInventoryItem releasedItem(ServiceOrderInventoryItem item) {
		return new ServiceOrderInventoryItem(item.getId(), item.getInventoryItemId(), item.getName(),
				item.getUnitPrice(), item.getReservedQuantity(), null, InventoryItemUsageStatus.RELEASED,
				item.getAddedAt(), at(3));
	}

	public ServiceOrderTestBuilder id(UUID id) {
		this.id = id;
		return this;
	}

	public ServiceOrderTestBuilder customerId(UUID customerId) {
		this.customerId = customerId;
		return this;
	}

	public ServiceOrderTestBuilder vehicleId(UUID vehicleId) {
		this.vehicleId = vehicleId;
		return this;
	}

	public ServiceOrderTestBuilder mechanicId(UUID mechanicId) {
		this.mechanicId = mechanicId;
		return this;
	}

	public ServiceOrderTestBuilder status(ServiceOrderStatus status) {
		this.status = status;
		return this;
	}

	public ServiceOrderTestBuilder notes(String notes) {
		this.notes = notes;
		return this;
	}

	public ServiceOrderTestBuilder diagnosisStartedAt(Instant at) {
		this.diagnosisStartedAt = at;
		return this;
	}

	public ServiceOrderTestBuilder diagnosisFinishedAt(Instant at) {
		this.diagnosisFinishedAt = at;
		return this;
	}

	public ServiceOrderTestBuilder executionStartedAt(Instant at) {
		this.executionStartedAt = at;
		return this;
	}

	public ServiceOrderTestBuilder executionFinishedAt(Instant at) {
		this.executionFinishedAt = at;
		return this;
	}

	public ServiceOrderTestBuilder finishedAt(Instant at) {
		this.finishedAt = at;
		return this;
	}

	public ServiceOrderTestBuilder deliveredAt(Instant at) {
		this.deliveredAt = at;
		return this;
	}

	public ServiceOrderTestBuilder repairJobs(List<ServiceOrderRepairJob> repairJobs) {
		this.repairJobs = repairJobs == null ? null : new ArrayList<>(repairJobs);
		return this;
	}

	public ServiceOrderTestBuilder inventoryItems(List<ServiceOrderInventoryItem> inventoryItems) {
		this.inventoryItems = inventoryItems == null ? null : new ArrayList<>(inventoryItems);
		return this;
	}

	/** Situação do orçamento gerado a partir das linhas; {@code null} = sem orçamento. */
	public ServiceOrderTestBuilder quoteStatus(QuoteStatus quoteStatus) {
		this.quoteStatus = quoteStatus;
		return this;
	}

	/** Orçamento exato, em vez do gerado a partir das linhas. */
	public ServiceOrderTestBuilder quote(Quote quote) {
		this.quote = quote;
		return this;
	}

	/** Histórico exato, em vez do montado a partir dos marcos. */
	public ServiceOrderTestBuilder statusHistory(List<ServiceOrderStatusChange> statusHistory) {
		this.statusHistory = statusHistory == null ? null : new ArrayList<>(statusHistory);
		this.statusHistoryGiven = true;
		return this;
	}

	/** Funcionário que abriu a OS, na primeira linha do histórico montado. */
	public ServiceOrderTestBuilder openedBy(UUID openedBy) {
		this.openedBy = openedBy;
		return this;
	}

	public ServiceOrderTestBuilder version(Long version) {
		this.version = version;
		return this;
	}

	public List<ServiceOrderRepairJob> repairJobs() {
		return repairJobs;
	}

	public List<ServiceOrderInventoryItem> inventoryItems() {
		return inventoryItems;
	}

	/** Orçamento com os totais das linhas atuais do builder. */
	public Quote generatedQuote(QuoteStatus quoteStatus) {
		Money services = repairJobs.stream()
			.map(ServiceOrderRepairJob::getTotalPrice)
			.reduce(Money.zero(Money.DEFAULT_CURRENCY), Money::plus);
		Money parts = inventoryItems.stream()
			.map(ServiceOrderInventoryItem::getReservedTotalPrice)
			.reduce(Money.zero(Money.DEFAULT_CURRENCY), Money::plus);
		return new Quote(id, services, parts, quoteStatus, at(2), quoteStatus == QuoteStatus.PENDING ? null : at(3));
	}

	/**
	 * Histórico coerente com os marcos atuais do builder: uma linha por marco preenchido,
	 * pelo funcionário que abriu a OS na abertura, pelo mecânico nas outras e sem
	 * funcionário na finalização pela reprovação do orçamento.
	 */
	public List<ServiceOrderStatusChange> historyFromMilestones(Quote builtQuote) {
		boolean rejected = builtQuote != null && builtQuote.getStatus() == QuoteStatus.REJECTED;
		List<ServiceOrderStatusChange> history = new ArrayList<>();
		history.add(new ServiceOrderStatusChange(UUID.randomUUID(), null, ServiceOrderStatus.RECEIVED, OPENED_AT,
				openedBy));
		ServiceOrderStatus previous = ServiceOrderStatus.RECEIVED;
		Instant[] milestones = { diagnosisStartedAt, diagnosisFinishedAt, executionStartedAt, finishedAt,
				deliveredAt };
		ServiceOrderStatus[] statuses = { ServiceOrderStatus.IN_DIAGNOSIS, ServiceOrderStatus.AWAITING_APPROVAL,
				ServiceOrderStatus.IN_PROGRESS, ServiceOrderStatus.FINISHED, ServiceOrderStatus.DELIVERED };
		for (int i = 0; i < statuses.length; i++) {
			if (milestones[i] == null) {
				continue;
			}
			UUID changedBy = rejected && statuses[i] == ServiceOrderStatus.FINISHED ? null : mechanicId;
			history.add(new ServiceOrderStatusChange(UUID.randomUUID(), previous, statuses[i], milestones[i],
					changedBy));
			previous = statuses[i];
		}
		return history;
	}

	public ServiceOrder build() {
		Quote builtQuote = quote != null ? quote : quoteStatus == null ? null : generatedQuote(quoteStatus);
		List<ServiceOrderStatusChange> history = statusHistoryGiven ? statusHistory
				: historyFromMilestones(builtQuote);
		return new ServiceOrder(id, customerId, vehicleId, mechanicId, status, notes, OPENED_AT, diagnosisStartedAt,
				diagnosisFinishedAt, executionStartedAt, executionFinishedAt, finishedAt, deliveredAt, repairJobs,
				inventoryItems, builtQuote, history, version);
	}

}
