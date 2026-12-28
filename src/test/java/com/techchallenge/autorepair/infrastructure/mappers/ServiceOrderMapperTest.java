package com.techchallenge.autorepair.infrastructure.mappers;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

import com.techchallenge.autorepair.core.domain.base.query.pagination.Pagination;
import com.techchallenge.autorepair.core.domain.commands.serviceorder.AddInventoryItemCommand;
import com.techchallenge.autorepair.core.domain.commands.serviceorder.AddRequestedRepairJobCommand;
import com.techchallenge.autorepair.core.domain.commands.serviceorder.AddUnrequestedRepairJobCommand;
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
import com.techchallenge.autorepair.core.domain.entities.ServiceOrderTestBuilder;
import com.techchallenge.autorepair.core.domain.enums.DocumentType;
import com.techchallenge.autorepair.core.domain.enums.InventoryItemUsageStatus;
import com.techchallenge.autorepair.core.domain.enums.QuoteStatus;
import com.techchallenge.autorepair.core.domain.enums.ServiceOrderStatus;
import com.techchallenge.autorepair.core.domain.exceptions.DomainException;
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
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class ServiceOrderMapperTest {

	private static final UUID ID = UUID.randomUUID();
	private static final UUID CUSTOMER_ID = UUID.randomUUID();
	private static final UUID VEHICLE_ID = UUID.randomUUID();
	private static final UUID MECHANIC_ID = UUID.randomUUID();
	private static final UUID OPENED_BY = UUID.randomUUID();
	/** O banco devolve a data no fuso da sessão; o domínio guarda o instante. */
	private static final OffsetDateTime OPENED_AT = OffsetDateTime.parse("2026-12-19T07:00:00-03:00");

	@Test
	void shouldMapTheOpenRequestToTheCommandWithTheValueObjects() {
		OpenServiceOrderCommand command = ServiceOrderMapper.toOpenCommand(
				new OpenServiceOrderRequestModel(DocumentType.CPF, "529.982.247-25", "abc-1d23", " Barulho ao frear "),
				OPENED_BY);

		assertThat(command.customerDocument()).isEqualTo(CustomerDocument.of(DocumentType.CPF, "52998224725"));
		assertThat(command.licensePlate()).isEqualTo(LicensePlate.of("ABC1D23"));
		assertThat(command.notes()).isEqualTo("Barulho ao frear");
		assertThat(command.employeeId()).isEqualTo(OPENED_BY);
	}

	@Test
	void shouldNotMapAnOpenRequestWithAnInvalidPlate() {
		assertThatThrownBy(() -> ServiceOrderMapper.toOpenCommand(
				new OpenServiceOrderRequestModel(DocumentType.CPF, "52998224725", "1234ABC", null), OPENED_BY))
			.isInstanceOf(DomainException.class);
	}

	@Test
	void shouldMapTheStatusQueryToTheCommandWithTheValueObjects() {
		CheckServiceOrderStatusCommand command = ServiceOrderMapper
			.toCheckStatusCommand(new ServiceOrderStatusQueryRequestModel(DocumentType.CPF, "529.982.247-25", "abc-1d23"));

		assertThat(command.customerDocument()).isEqualTo(CustomerDocument.of(DocumentType.CPF, "52998224725"));
		assertThat(command.licensePlate()).isEqualTo(LicensePlate.of("ABC1D23"));
	}

	@Test
	void shouldNotMapAStatusQueryWithAnInvalidDocument() {
		assertThatThrownBy(() -> ServiceOrderMapper
			.toCheckStatusCommand(new ServiceOrderStatusQueryRequestModel(DocumentType.CPF, "11111111111", "ABC1D23")))
			.isInstanceOf(DomainException.class);
	}

	@Test
	void shouldShowTheCustomerTheProgressOfTheOrderWithoutTheWorkshopData() {
		ServiceOrder inProgress = ServiceOrderTestBuilder.inStatus(ServiceOrderStatus.IN_PROGRESS).build();

		ServiceOrderTrackingResponseModel response = ServiceOrderMapper.toTrackingResponse(inProgress);

		assertThat(response.id()).isEqualTo(inProgress.getId());
		assertThat(response.status()).isEqualTo(ServiceOrderStatus.IN_PROGRESS);
		assertThat(response.statusDescription()).isEqualTo(ServiceOrderStatus.IN_PROGRESS.getDescription());
		assertThat(response.openedAt()).isEqualTo(inProgress.getOpenedAt());
		assertThat(response.diagnosisStartedAt()).isEqualTo(inProgress.getDiagnosisStartedAt());
		assertThat(response.diagnosisFinishedAt()).isEqualTo(inProgress.getDiagnosisFinishedAt());
		assertThat(response.executionStartedAt()).isEqualTo(inProgress.getExecutionStartedAt());
		assertThat(response.executionFinishedAt()).isNull();
		assertThat(response.finishedAt()).isNull();
		assertThat(response.deliveredAt()).isNull();
		assertThat(response.quote().status()).isEqualTo(QuoteStatus.APPROVED);
		assertThat(response.quote().totalAmount().amount())
			.isEqualByComparingTo(inProgress.getQuote().orElseThrow().getTotalAmount().amount());
		assertThat(response.statusHistory())
			.extracting(ServiceOrderTrackingStatusChangeResponseModel::fromStatus,
					ServiceOrderTrackingStatusChangeResponseModel::toStatus,
					ServiceOrderTrackingStatusChangeResponseModel::changedAt)
			.containsExactlyElementsOf(inProgress.getStatusHistory()
				.stream()
				.map(change -> tuple(change.getFromStatus(), change.getToStatus(), change.getChangedAt()))
				.toList());
		// Nada interno da oficina: nem o mecânico, nem quem executou cada transição
		assertThat(ServiceOrderTrackingResponseModel.class.getRecordComponents())
			.extracting(component -> component.getName())
			.doesNotContain("mechanicId", "customerId", "vehicleId", "notes", "inventoryItems");
		assertThat(ServiceOrderTrackingStatusChangeResponseModel.class.getRecordComponents())
			.extracting(component -> component.getName())
			.doesNotContain("changedBy");
	}

	@Test
	void shouldShowTheCustomerAReceivedOrderWithoutQuote() {
		ServiceOrder received = ServiceOrderTestBuilder.inStatus(ServiceOrderStatus.RECEIVED).build();

		ServiceOrderTrackingResponseModel response = ServiceOrderMapper.toTrackingResponse(received);

		assertThat(response.quote()).isNull();
		assertThat(response.diagnosisStartedAt()).isNull();
		assertThat(response.statusHistory()).singleElement()
			.satisfies(change -> assertThat(change.toStatus()).isEqualTo(ServiceOrderStatus.RECEIVED));
	}

	@Test
	void shouldMapTheStatusHistoryRowsToTheAggregateAndTheResponse() {
		ServiceOrderDbModel row = new ServiceOrderDbModel(ID, CUSTOMER_ID, VEHICLE_ID, MECHANIC_ID,
				ServiceOrderStatus.IN_DIAGNOSIS, null, OPENED_AT, OPENED_AT.plusHours(1), null, null, null, null, null,
				1);
		ServiceOrderRepairJobDbModel job = new ServiceOrderRepairJobDbModel(UUID.randomUUID(), UUID.randomUUID(),
				"Alinhamento", new BigDecimal("80.000"), 1, true, OPENED_AT.plusHours(1));
		List<ServiceOrderStatusChangeDbModel> history = historyOf(row);

		ServiceOrder order = ServiceOrderMapper.toDomain(row, List.of(job), List.of(), null, history);
		ServiceOrderResponseModel response = ServiceOrderMapper.toResponse(order);

		assertThat(order.getStatusHistory()).extracting(ServiceOrderStatusChange::getId)
			.containsExactly(history.get(0).id(), history.get(1).id());
		assertThat(response.statusHistory())
			.extracting(ServiceOrderStatusChangeResponseModel::fromStatus, ServiceOrderStatusChangeResponseModel::toStatus,
					ServiceOrderStatusChangeResponseModel::changedAt, ServiceOrderStatusChangeResponseModel::changedBy)
			.containsExactly(tuple(null, ServiceOrderStatus.RECEIVED, Instant.parse("2026-12-19T10:00:00Z"), OPENED_BY),
					tuple(ServiceOrderStatus.RECEIVED, ServiceOrderStatus.IN_DIAGNOSIS,
							Instant.parse("2026-12-19T11:00:00Z"), MECHANIC_ID));
	}

	@Test
	void shouldShowTheCustomerRejectionWithoutAnEmployeeInTheResponse() {
		ServiceOrder rejected = ServiceOrderTestBuilder.inStatus(ServiceOrderStatus.FINISHED, QuoteStatus.REJECTED)
			.build();

		assertThat(ServiceOrderMapper.toResponse(rejected).statusHistory().getLast()).satisfies(change -> {
			assertThat(change.fromStatus()).isEqualTo(ServiceOrderStatus.AWAITING_APPROVAL);
			assertThat(change.toStatus()).isEqualTo(ServiceOrderStatus.FINISHED);
			assertThat(change.changedBy()).isNull();
		});
	}

	@Test
	void shouldMapTheOrderToTheResponse() {
		ServiceOrder order = ServiceOrderMapper.toDomain(receivedRow(), List.of(), List.of(), null,
				historyOf(receivedRow()));

		ServiceOrderResponseModel response = ServiceOrderMapper.toResponse(order);

		assertThat(response.id()).isEqualTo(ID);
		assertThat(response.customerId()).isEqualTo(CUSTOMER_ID);
		assertThat(response.vehicleId()).isEqualTo(VEHICLE_ID);
		assertThat(response.status()).isEqualTo(ServiceOrderStatus.RECEIVED);
		assertThat(response.notes()).isEqualTo(order.getNotes());
		assertThat(response.openedAt()).isEqualTo(Instant.parse("2026-12-19T10:00:00Z"));
		assertThat(response.mechanicId()).isNull();
		assertThat(response.diagnosisStartedAt()).isNull();
		assertThat(response.requestedRepairJobs()).isEmpty();
		assertThat(response.unrequestedRepairJobs()).isEmpty();
		assertThat(response.inventoryItems()).isEmpty();
	}

	@Test
	void shouldMapTheAddInventoryItemRequestToTheCommandWithTheQuantity() {
		UUID inventoryItemId = UUID.randomUUID();

		AddInventoryItemCommand command = ServiceOrderMapper.toAddInventoryItemCommand(ID,
				new AddInventoryItemRequestModel(inventoryItemId, new BigDecimal("4.5")), MECHANIC_ID);

		assertThat(command).isEqualTo(new AddInventoryItemCommand(ID, inventoryItemId,
				Quantity.of(new BigDecimal("4.5")), MECHANIC_ID));
	}

	@Test
	void shouldMapTheUsageAndTheReleaseOfAnInventoryItemToTheCommands() {
		UUID inventoryItemId = UUID.randomUUID();

		assertThat(ServiceOrderMapper.toUseInventoryItemCommand(ID, inventoryItemId,
				new UseInventoryItemRequestModel(new BigDecimal("4.5")), MECHANIC_ID))
			.isEqualTo(new UseInventoryItemCommand(ID, inventoryItemId, Quantity.of(new BigDecimal("4.5")),
					MECHANIC_ID));
		assertThat(ServiceOrderMapper.toReleaseInventoryItemReservationCommand(ID, inventoryItemId, MECHANIC_ID))
			.isEqualTo(new ReleaseInventoryItemReservationCommand(ID, inventoryItemId, MECHANIC_ID));
	}

	@Test
	void shouldMapTheReservedInventoryItemsToTheResponse() {
		ServiceOrderDbModel row = new ServiceOrderDbModel(ID, CUSTOMER_ID, VEHICLE_ID, MECHANIC_ID,
				ServiceOrderStatus.IN_DIAGNOSIS, null, OPENED_AT, OPENED_AT.plusHours(1), null, null, null, null, null,
				1);
		ServiceOrderInventoryItemDbModel oil = new ServiceOrderInventoryItemDbModel(UUID.randomUUID(),
				UUID.randomUUID(), "Óleo 5W30", new BigDecimal("45.500"), new BigDecimal("4.500"), null,
				InventoryItemUsageStatus.RESERVED, OPENED_AT.plusHours(1), null);

		ServiceOrderResponseModel response = ServiceOrderMapper
			.toResponse(ServiceOrderMapper.toDomain(row, List.of(), List.of(oil), null, historyOf(row)));

		assertThat(response.inventoryItems()).singleElement().satisfies(item -> {
			assertThat(item.id()).isEqualTo(oil.id());
			assertThat(item.inventoryItemId()).isEqualTo(oil.inventoryItemId());
			assertThat(item.name()).isEqualTo("Óleo 5W30");
			assertThat(item.unitPrice().amount()).isEqualByComparingTo("45.5");
			assertThat(item.reservedQuantity()).isEqualByComparingTo("4.5");
			assertThat(item.usedQuantity()).isNull();
			assertThat(item.usageStatus()).isEqualTo(InventoryItemUsageStatus.RESERVED);
			assertThat(item.reservedTotalPrice().amount()).isEqualByComparingTo("204.75");
			assertThat(item.addedAt()).isEqualTo(Instant.parse("2026-12-19T11:00:00Z"));
			assertThat(item.resolvedAt()).isNull();
		});
	}

	@Test
	void shouldShowTheUsedQuantityOfAUsedItemInTheResponse() {
		ServiceOrderInventoryItem used = new ServiceOrderInventoryItem(UUID.randomUUID(), UUID.randomUUID(), "Filtro",
				Money.of(BigDecimal.TEN), Quantity.of(2), Quantity.of(1), InventoryItemUsageStatus.USED,
				Instant.parse("2026-12-19T11:00:00Z"), Instant.parse("2026-12-19T15:00:00Z"));

		assertThat(ServiceOrderMapper.toResponse(used).usedQuantity()).isEqualByComparingTo("1");
		assertThat(ServiceOrderMapper.toResponse(used).resolvedAt()).isEqualTo(Instant.parse("2026-12-19T15:00:00Z"));
	}

	@Test
	void shouldMapTheAddRepairJobRequestToTheRequestedAndUnrequestedCommands() {
		UUID repairJobId = UUID.randomUUID();
		AddRepairJobRequestModel request = new AddRepairJobRequestModel(repairJobId, null);

		AddRequestedRepairJobCommand requested = ServiceOrderMapper.toAddRequestedRepairJobCommand(ID, request,
				MECHANIC_ID);
		AddUnrequestedRepairJobCommand unrequested = ServiceOrderMapper.toAddUnrequestedRepairJobCommand(ID,
				new AddRepairJobRequestModel(repairJobId, 2), MECHANIC_ID);

		assertThat(requested).isEqualTo(new AddRequestedRepairJobCommand(ID, repairJobId, 1, MECHANIC_ID));
		assertThat(unrequested).isEqualTo(new AddUnrequestedRepairJobCommand(ID, repairJobId, 2, MECHANIC_ID));
	}

	@Test
	void shouldSeparateTheRequestedAndUnrequestedRepairJobsInTheResponse() {
		ServiceOrderDbModel row = new ServiceOrderDbModel(ID, CUSTOMER_ID, VEHICLE_ID, MECHANIC_ID,
				ServiceOrderStatus.IN_DIAGNOSIS, null, OPENED_AT, OPENED_AT.plusHours(1), null, null, null, null, null,
				1);
		ServiceOrderRepairJobDbModel oilChange = new ServiceOrderRepairJobDbModel(UUID.randomUUID(),
				UUID.randomUUID(), "Troca de óleo", new BigDecimal("120.000"), 1, true, OPENED_AT.plusHours(1));
		ServiceOrderRepairJobDbModel alignment = new ServiceOrderRepairJobDbModel(UUID.randomUUID(),
				UUID.randomUUID(), "Alinhamento", new BigDecimal("80.000"), 2, false, OPENED_AT.plusHours(1));

		ServiceOrderResponseModel response = ServiceOrderMapper
			.toResponse(ServiceOrderMapper.toDomain(row, List.of(oilChange, alignment), List.of(), null, historyOf(row)));

		assertThat(response.mechanicId()).isEqualTo(MECHANIC_ID);
		assertThat(response.diagnosisStartedAt()).isEqualTo(Instant.parse("2026-12-19T11:00:00Z"));
		assertThat(response.requestedRepairJobs()).singleElement().satisfies(job -> {
			assertThat(job.id()).isEqualTo(oilChange.id());
			assertThat(job.repairJobId()).isEqualTo(oilChange.repairJobId());
			assertThat(job.name()).isEqualTo("Troca de óleo");
			assertThat(job.quantity()).isEqualTo(1);
		});
		assertThat(response.unrequestedRepairJobs()).singleElement().satisfies(job -> {
			assertThat(job.name()).isEqualTo("Alinhamento");
			assertThat(job.unitPrice().amount()).isEqualByComparingTo("80");
			assertThat(job.unitPrice().currency()).isEqualTo("BRL");
			assertThat(job.totalPrice().amount()).isEqualByComparingTo("160");
			assertThat(job.addedAt()).isEqualTo(Instant.parse("2026-12-19T11:00:00Z"));
		});
	}

	@Test
	void shouldMapAReceivedRowToTheAggregate() {
		ServiceOrder order = ServiceOrderMapper.toDomain(receivedRow(), List.of(), List.of(), null, historyOf(receivedRow()));

		assertThat(order.getId()).isEqualTo(ID);
		assertThat(order.getCustomerId()).isEqualTo(CUSTOMER_ID);
		assertThat(order.getVehicleId()).isEqualTo(VEHICLE_ID);
		assertThat(order.getStatus()).isEqualTo(ServiceOrderStatus.RECEIVED);
		assertThat(order.getOpenedAt()).isEqualTo(Instant.parse("2026-12-19T10:00:00Z"));
		assertThat(order.getDiagnosisStartedAt()).isNull();
		assertThat(order.getQuote()).isEmpty();
		assertThat(order.getVersion()).isEqualTo(2L);
	}

	@Test
	void shouldMapTheInternalEntities() {
		ServiceOrderDbModel row = new ServiceOrderDbModel(ID, CUSTOMER_ID, VEHICLE_ID, MECHANIC_ID,
				ServiceOrderStatus.AWAITING_APPROVAL, null, OPENED_AT, OPENED_AT.plusHours(1), OPENED_AT.plusHours(2),
				null, null, null, null, 0);
		ServiceOrderRepairJobDbModel job = new ServiceOrderRepairJobDbModel(UUID.randomUUID(), UUID.randomUUID(),
				"Alinhamento", new BigDecimal("80.000"), 2, false, OPENED_AT.plusHours(1));
		ServiceOrderInventoryItemDbModel item = new ServiceOrderInventoryItemDbModel(UUID.randomUUID(),
				UUID.randomUUID(), "Óleo 5W30", new BigDecimal("45.500"), new BigDecimal("4.500"), null,
				InventoryItemUsageStatus.RESERVED, OPENED_AT.plusHours(1), null);
		QuoteDbModel quote = new QuoteDbModel(ID, new BigDecimal("160.000"), new BigDecimal("204.750"),
				QuoteStatus.PENDING, OPENED_AT.plusHours(2), null);

		ServiceOrder order = ServiceOrderMapper.toDomain(row, List.of(job), List.of(item), quote, historyOf(row));

		ServiceOrderRepairJob mappedJob = order.getRepairJobs().getFirst();
		assertThat(mappedJob.getName()).isEqualTo("Alinhamento");
		assertThat(mappedJob.getUnitPrice()).isEqualTo(Money.of(new BigDecimal("80")));
		assertThat(mappedJob.isRequestedByCustomer()).isFalse();
		ServiceOrderInventoryItem mappedItem = order.getInventoryItems().getFirst();
		assertThat(mappedItem.getReservedQuantity()).isEqualTo(Quantity.of(new BigDecimal("4.5")));
		assertThat(mappedItem.getUsedQuantity()).isNull();
		Quote mappedQuote = order.getQuote().orElseThrow();
		assertThat(mappedQuote.getTotalAmount()).isEqualTo(Money.of(new BigDecimal("364.75")));
		assertThat(mappedQuote.getGeneratedAt()).isEqualTo(Instant.parse("2026-12-19T12:00:00Z"));
	}

	@Test
	void shouldMapTheFinishDiagnosisRequestToTheCommand() {
		assertThat(ServiceOrderMapper.toFinishDiagnosisCommand(ID, MECHANIC_ID))
			.isEqualTo(new FinishDiagnosisCommand(ID, MECHANIC_ID));
	}

	@Test
	void shouldShowTheDiagnosisEndAndTheQuoteInTheResponse() {
		ServiceOrderDbModel row = new ServiceOrderDbModel(ID, CUSTOMER_ID, VEHICLE_ID, MECHANIC_ID,
				ServiceOrderStatus.AWAITING_APPROVAL, null, OPENED_AT, OPENED_AT.plusHours(1), OPENED_AT.plusHours(2),
				null, null, null, null, 0);
		ServiceOrderRepairJobDbModel job = new ServiceOrderRepairJobDbModel(UUID.randomUUID(), UUID.randomUUID(),
				"Alinhamento", new BigDecimal("80.000"), 2, false, OPENED_AT.plusHours(1));
		QuoteDbModel quote = new QuoteDbModel(ID, new BigDecimal("160.000"), BigDecimal.ZERO, QuoteStatus.PENDING,
				OPENED_AT.plusHours(2), null);

		ServiceOrderResponseModel response = ServiceOrderMapper
			.toResponse(ServiceOrderMapper.toDomain(row, List.of(job), List.of(), quote, historyOf(row)));

		assertThat(response.diagnosisFinishedAt()).isEqualTo(Instant.parse("2026-12-19T12:00:00Z"));
		assertThat(response.quote()).satisfies(mapped -> {
			assertThat(mapped.servicesTotal().amount()).isEqualByComparingTo("160");
			assertThat(mapped.partsTotal().amount()).isEqualByComparingTo("0");
			assertThat(mapped.totalAmount().amount()).isEqualByComparingTo("160");
			assertThat(mapped.totalAmount().currency()).isEqualTo("BRL");
			assertThat(mapped.status()).isEqualTo(QuoteStatus.PENDING);
			assertThat(mapped.generatedAt()).isEqualTo(Instant.parse("2026-12-19T12:00:00Z"));
			assertThat(mapped.decidedAt()).isNull();
		});
	}

	@Test
	void shouldTellInTheFinishDiagnosisResponseWhetherTheQuoteWasEmailed() {
		ServiceOrder order = ServiceOrderMapper.toDomain(receivedRow(), List.of(), List.of(), null, historyOf(receivedRow()));

		FinishDiagnosisResponseModel sent = ServiceOrderMapper.toResponse(new FinishDiagnosisResult(order, true));
		FinishDiagnosisResponseModel notSent = ServiceOrderMapper.toResponse(new FinishDiagnosisResult(order, false));

		assertThat(sent.serviceOrder().id()).isEqualTo(ID);
		assertThat(sent.quoteEmailSent()).isTrue();
		assertThat(notSent.quoteEmailSent()).isFalse();
	}

	@Test
	void shouldMapTheExecutionAndDeliveryRequestsToTheCommands() {
		assertThat(ServiceOrderMapper.toStartExecutionCommand(ID, MECHANIC_ID))
			.isEqualTo(new StartExecutionCommand(ID, MECHANIC_ID));
		assertThat(ServiceOrderMapper.toFinishExecutionCommand(ID, MECHANIC_ID))
			.isEqualTo(new FinishExecutionCommand(ID, MECHANIC_ID));
		assertThat(ServiceOrderMapper.toDeliverVehicleCommand(ID, MECHANIC_ID))
			.isEqualTo(new DeliverVehicleCommand(ID, MECHANIC_ID));
	}

	@Test
	void shouldShowTheExecutionTheFinishingAndTheDeliveryInTheResponse() {
		ServiceOrder delivered = ServiceOrderTestBuilder.inStatus(ServiceOrderStatus.DELIVERED).build();

		ServiceOrderResponseModel response = ServiceOrderMapper.toResponse(delivered);

		assertThat(response.status()).isEqualTo(ServiceOrderStatus.DELIVERED);
		assertThat(response.executionStartedAt()).isEqualTo(delivered.getExecutionStartedAt());
		assertThat(response.executionFinishedAt()).isEqualTo(delivered.getExecutionFinishedAt());
		assertThat(response.finishedAt()).isEqualTo(delivered.getFinishedAt());
		assertThat(response.deliveredAt()).isEqualTo(delivered.getDeliveredAt());
	}

	@Test
	void shouldTellInTheFinishExecutionResponseWhetherTheCustomerWasEmailed() {
		ServiceOrder finished = ServiceOrderTestBuilder.inStatus(ServiceOrderStatus.FINISHED).build();

		FinishExecutionResponseModel sent = ServiceOrderMapper.toResponse(new FinishExecutionResult(finished, true));
		FinishExecutionResponseModel notSent = ServiceOrderMapper
			.toResponse(new FinishExecutionResult(finished, false));

		assertThat(sent.serviceOrder().id()).isEqualTo(finished.getId());
		assertThat(sent.serviceOrder().finishedAt()).isEqualTo(finished.getFinishedAt());
		assertThat(sent.finishedOrderEmailSent()).isTrue();
		assertThat(notSent.finishedOrderEmailSent()).isFalse();
	}

	@Test
	void shouldLeaveTheQuoteOutOfTheResponseBeforeTheDiagnosisEnds() {
		ServiceOrderResponseModel response = ServiceOrderMapper
			.toResponse(ServiceOrderMapper.toDomain(receivedRow(), List.of(), List.of(), null, historyOf(receivedRow())));

		assertThat(response.diagnosisFinishedAt()).isNull();
		assertThat(response.quote()).isNull();
	}

	@Test
	void shouldMapTheUsedQuantityOfAUsedItem() {
		ServiceOrderInventoryItem item = ServiceOrderMapper.toDomain(new ServiceOrderInventoryItemDbModel(
				UUID.randomUUID(), UUID.randomUUID(), "Filtro", BigDecimal.TEN, new BigDecimal("2"), BigDecimal.ONE,
				InventoryItemUsageStatus.USED, OPENED_AT, OPENED_AT.plusHours(3)));

		assertThat(item.getUsedQuantity()).isEqualTo(Quantity.of(1));
		assertThat(item.getResolvedAt()).isEqualTo(OPENED_AT.plusHours(3).toInstant());
	}

	@Test
	void shouldRefuseAnInconsistentRow() {
		ServiceOrderDbModel inDiagnosisWithoutMechanic = new ServiceOrderDbModel(ID, CUSTOMER_ID, VEHICLE_ID, null,
				ServiceOrderStatus.IN_DIAGNOSIS, null, OPENED_AT, OPENED_AT, null, null, null, null, null, 0);

		assertThatThrownBy(() -> ServiceOrderMapper.toDomain(inDiagnosisWithoutMechanic, List.of(), List.of(), null,
				historyOf(inDiagnosisWithoutMechanic)))
			.isInstanceOf(DomainException.class);
	}

	@Test
	void shouldMapTheListingFiltersToTheQueryWithTheStatusNames() {
		UUID vehicleId = UUID.randomUUID();

		SearchServiceOrdersCommand command = ServiceOrderMapper.toSearchCommand(
				List.of(ServiceOrderStatus.RECEIVED, ServiceOrderStatus.IN_DIAGNOSIS), CUSTOMER_ID, vehicleId, 2, 10);

		assertThat(command.statuses()).containsExactlyInAnyOrder("RECEIVED", "IN_DIAGNOSIS");
		assertThat(command.customerId()).isEqualTo(CUSTOMER_ID);
		assertThat(command.vehicleId()).isEqualTo(vehicleId);
		assertThat(command.pagination()).isEqualTo(new Pagination(2, 10));
		assertThat(ServiceOrderMapper.toSearchCommand(null, null, null, 0, 20).statuses()).isEmpty();
	}

	@Test
	void shouldDisregardABlankStatusInTheListingFilters() {
		List<ServiceOrderStatus> withBlank = new ArrayList<>();
		withBlank.add(null);
		withBlank.add(ServiceOrderStatus.RECEIVED);

		assertThat(ServiceOrderMapper.toSearchCommand(withBlank, null, null, 0, 20).statuses())
			.containsExactly("RECEIVED");
		assertThat(ServiceOrderMapper.toSearchCommand(Collections.singletonList(null), null, null, 0, 20)
			.statuses()).isEmpty();
	}

	@Test
	void shouldMapTheDetailRequestToTheQuery() {
		assertThat(ServiceOrderMapper.toViewDetailsCommand(ID)).isEqualTo(new ViewServiceOrderDetailsCommand(ID));
	}

	@Test
	void shouldMapAListingRowToTheSummaryAndTheResponse() {
		ServiceOrderSummaryDbModel row = new ServiceOrderSummaryDbModel(ID, ServiceOrderStatus.AWAITING_APPROVAL,
				CUSTOMER_ID, "Maria Silva", VEHICLE_ID, "ABC1D23", MECHANIC_ID, OPENED_AT, new BigDecimal("484.750"));

		ServiceOrderSummaryResult summary = ServiceOrderMapper.toDomain(row);
		ServiceOrderSummaryResponseModel response = ServiceOrderMapper.toResponse(summary);

		assertThat(summary.licensePlate()).isEqualTo(LicensePlate.of("ABC1D23"));
		assertThat(summary.openedAt()).isEqualTo(Instant.parse("2026-12-19T10:00:00Z"));
		assertThat(summary.quoteTotalAmount()).isEqualTo(Money.of(new BigDecimal("484.75")));
		assertThat(response.id()).isEqualTo(ID);
		assertThat(response.status()).isEqualTo(ServiceOrderStatus.AWAITING_APPROVAL);
		assertThat(response.customerId()).isEqualTo(CUSTOMER_ID);
		assertThat(response.customerName()).isEqualTo("Maria Silva");
		assertThat(response.vehicleId()).isEqualTo(VEHICLE_ID);
		assertThat(response.licensePlate()).isEqualTo("ABC1D23");
		assertThat(response.mechanicId()).isEqualTo(MECHANIC_ID);
		assertThat(response.openedAt()).isEqualTo(Instant.parse("2026-12-19T10:00:00Z"));
		assertThat(response.quoteTotalAmount().amount()).isEqualByComparingTo("484.75");
		assertThat(response.quoteTotalAmount().currency()).isEqualTo("BRL");
	}

	@Test
	void shouldLeaveTheQuoteTotalAndTheMechanicOutOfAReceivedOrderInTheListing() {
		ServiceOrderSummaryDbModel row = new ServiceOrderSummaryDbModel(ID, ServiceOrderStatus.RECEIVED, CUSTOMER_ID,
				"Maria Silva", VEHICLE_ID, "ABC1D23", null, OPENED_AT, null);

		ServiceOrderSummaryResponseModel response = ServiceOrderMapper.toResponse(ServiceOrderMapper.toDomain(row));

		assertThat(response.mechanicId()).isNull();
		assertThat(response.quoteTotalAmount()).isNull();
	}

	@Test
	void shouldWriteInstantsInUtc() {
		assertThat(ServiceOrderMapper.toTimestamp(Instant.parse("2026-12-19T10:00:00Z")))
			.isEqualTo(OffsetDateTime.of(2026, 12, 19, 10, 0, 0, 0, ZoneOffset.UTC));
		assertThat(ServiceOrderMapper.toTimestamp(null)).isNull();
	}

	private static ServiceOrderDbModel receivedRow() {
		return new ServiceOrderDbModel(ID, CUSTOMER_ID, VEHICLE_ID, null, ServiceOrderStatus.RECEIVED, "Barulho",
				OPENED_AT, null, null, null, null, null, null, 2);
	}

	/**
	 * Linhas do histórico coerentes com os marcos da linha da OS, como o banco as guarda:
	 * a abertura por quem abriu a OS e as outras transições pelo mecânico.
	 */
	private static List<ServiceOrderStatusChangeDbModel> historyOf(ServiceOrderDbModel row) {
		List<ServiceOrderStatusChangeDbModel> history = new ArrayList<>();
		history.add(new ServiceOrderStatusChangeDbModel(UUID.randomUUID(), null, ServiceOrderStatus.RECEIVED,
				row.openedAt(), OPENED_BY));
		OffsetDateTime[] milestones = { row.diagnosisStartedAt(), row.diagnosisFinishedAt(), row.executionStartedAt(),
				row.finishedAt(), row.deliveredAt() };
		ServiceOrderStatus[] statuses = { ServiceOrderStatus.IN_DIAGNOSIS, ServiceOrderStatus.AWAITING_APPROVAL,
				ServiceOrderStatus.IN_PROGRESS, ServiceOrderStatus.FINISHED, ServiceOrderStatus.DELIVERED };
		ServiceOrderStatus previous = ServiceOrderStatus.RECEIVED;
		for (int i = 0; i < statuses.length; i++) {
			if (milestones[i] != null) {
				history.add(new ServiceOrderStatusChangeDbModel(UUID.randomUUID(), previous, statuses[i],
						milestones[i], MECHANIC_ID));
				previous = statuses[i];
			}
		}
		return history;
	}

	@Test
	void shouldMapTheAverageExecutionTimeFromSeconds() {
		assertThat(ServiceOrderMapper.toDomain(new AverageExecutionTimeDbModel(5400L, 2)))
			.isEqualTo(new AverageExecutionTimeResult(Duration.ofMinutes(90), 2));
	}

	@Test
	void shouldKeepTheAverageExecutionTimeAbsentWithoutOrders() {
		assertThat(ServiceOrderMapper.toDomain(new AverageExecutionTimeDbModel(null, 0)))
			.isEqualTo(new AverageExecutionTimeResult(null, 0));
	}

	@Test
	void shouldMapTheDatesToTheAverageExecutionTimeCommand() {
		LocalDate startDate = LocalDate.parse("2026-12-01");
		LocalDate endDate = LocalDate.parse("2026-12-31");

		assertThat(ServiceOrderMapper.toCalculateAverageExecutionTimeCommand(startDate, endDate).period())
			.isEqualTo(new Period(startDate, endDate));
		assertThat(ServiceOrderMapper.toCalculateAverageExecutionTimeCommand(null, null).period())
			.isEqualTo(new Period(null, null));
	}

	@ParameterizedTest
	@CsvSource({ "5400, 1.50", "600, 0.17", "17, 0.00", "18, 0.01", "180000, 50.00" })
	void shouldShowTheAverageExecutionTimeInHoursWithTwoDecimalPlaces(long seconds, BigDecimal hours) {
		assertThat(ServiceOrderMapper.toResponse(new AverageExecutionTimeResult(Duration.ofSeconds(seconds), 2)))
			.isEqualTo(new AverageExecutionTimeResponseModel(hours, 2));
	}

	@Test
	void shouldShowNoAverageExecutionTimeWithoutOrders() {
		assertThat(ServiceOrderMapper.toResponse(new AverageExecutionTimeResult(null, 0)))
			.isEqualTo(new AverageExecutionTimeResponseModel(null, 0));
	}

}
