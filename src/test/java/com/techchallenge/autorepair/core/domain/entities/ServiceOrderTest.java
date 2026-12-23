package com.techchallenge.autorepair.core.domain.entities;

import static com.techchallenge.autorepair.core.domain.entities.ServiceOrderTestBuilder.at;
import static com.techchallenge.autorepair.core.domain.entities.ServiceOrderTestBuilder.inStatus;
import static com.techchallenge.autorepair.core.domain.entities.ServiceOrderTestBuilder.repairJob;
import static com.techchallenge.autorepair.core.domain.entities.ServiceOrderTestBuilder.reservedItem;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

import com.techchallenge.autorepair.core.domain.enums.InventoryItemUsageStatus;
import com.techchallenge.autorepair.core.domain.enums.QuoteStatus;
import com.techchallenge.autorepair.core.domain.enums.ServiceOrderStatus;
import com.techchallenge.autorepair.core.domain.exceptions.DomainException;
import com.techchallenge.autorepair.core.domain.valueobjects.Money;
import com.techchallenge.autorepair.core.domain.valueobjects.Quantity;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

class ServiceOrderTest {

	private static final UUID CUSTOMER_ID = UUID.randomUUID();
	private static final UUID VEHICLE_ID = UUID.randomUUID();
	private static final UUID OPENED_BY = UUID.randomUUID();

	// Abertura

	@Test
	void shouldOpenAsReceivedWithoutMechanicItemsOrQuote() {
		ServiceOrder order = ServiceOrder.open(CUSTOMER_ID, VEHICLE_ID, "  Barulho ao frear  ", at(0), OPENED_BY);

		assertThat(order.getId()).isNotNull();
		assertThat(order.getCustomerId()).isEqualTo(CUSTOMER_ID);
		assertThat(order.getVehicleId()).isEqualTo(VEHICLE_ID);
		assertThat(order.getStatus()).isEqualTo(ServiceOrderStatus.RECEIVED);
		assertThat(order.getNotes()).isEqualTo("Barulho ao frear");
		assertThat(order.getOpenedAt()).isEqualTo(at(0));
		assertThat(order.getMechanicId()).isNull();
		assertThat(order.getRepairJobs()).isEmpty();
		assertThat(order.getInventoryItems()).isEmpty();
		assertThat(order.getQuote()).isEmpty();
		assertThat(order.getDiagnosisStartedAt()).isNull();
		assertThat(order.getDiagnosisFinishedAt()).isNull();
		assertThat(order.getExecutionStartedAt()).isNull();
		assertThat(order.getExecutionFinishedAt()).isNull();
		assertThat(order.getFinishedAt()).isNull();
		assertThat(order.getDeliveredAt()).isNull();
		assertThat(order.getVersion()).isNull();
		assertThat(order.getStatusHistory()).singleElement().satisfies(change -> {
			assertThat(change.getFromStatus()).isNull();
			assertThat(change.getToStatus()).isEqualTo(ServiceOrderStatus.RECEIVED);
			assertThat(change.getChangedAt()).isEqualTo(at(0));
			assertThat(change.getChangedBy()).isEqualTo(OPENED_BY);
		});
	}

	@Test
	void shouldNotOpenWithoutTheEmployeeWhoOpensIt() {
		assertThatThrownBy(() -> ServiceOrder.open(CUSTOMER_ID, VEHICLE_ID, null, at(0), null))
			.isInstanceOf(DomainException.class)
			.hasMessage("O funcionário que levou a OS ao status Recebida é obrigatório no histórico.");
	}

	@Test
	void shouldOpenEachOrderWithItsOwnId() {
		assertThat(ServiceOrder.open(CUSTOMER_ID, VEHICLE_ID, null, at(0), OPENED_BY).getId())
			.isNotEqualTo(ServiceOrder.open(CUSTOMER_ID, VEHICLE_ID, null, at(0), OPENED_BY).getId());
	}

	@ParameterizedTest
	@NullAndEmptySource
	@ValueSource(strings = "   ")
	void shouldTreatBlankNotesAsAbsent(String notes) {
		assertThat(ServiceOrder.open(CUSTOMER_ID, VEHICLE_ID, notes, at(0), OPENED_BY).getNotes()).isNull();
	}

	@Test
	void shouldLimitTheNotesLength() {
		assertThat(ServiceOrder.open(CUSTOMER_ID, VEHICLE_ID, "n".repeat(2000), at(0), OPENED_BY).getNotes()).hasSize(2000);
		assertThatThrownBy(() -> ServiceOrder.open(CUSTOMER_ID, VEHICLE_ID, "n".repeat(2001), at(0), OPENED_BY))
			.isInstanceOf(DomainException.class)
			.hasMessage("As observações da OS devem ter no máximo 2000 caracteres.");
	}

	@Test
	void shouldNotOpenWithoutCustomer() {
		assertThatThrownBy(() -> ServiceOrder.open(null, VEHICLE_ID, null, at(0), OPENED_BY))
			.isInstanceOf(DomainException.class)
			.hasMessage("O cliente da OS é obrigatório.");
	}

	@Test
	void shouldNotOpenWithoutVehicle() {
		assertThatThrownBy(() -> ServiceOrder.open(CUSTOMER_ID, null, null, at(0), OPENED_BY))
			.isInstanceOf(DomainException.class)
			.hasMessage("O veículo da OS é obrigatório.");
	}

	@Test
	void shouldNotOpenWithoutOpeningDate() {
		assertThatThrownBy(() -> ServiceOrder.open(CUSTOMER_ID, VEHICLE_ID, null, null, OPENED_BY))
			.isInstanceOf(DomainException.class)
			.hasMessage("A data de abertura da OS é obrigatória.");
	}

	@Test
	void shouldNotExistWithoutIdOrStatus() {
		assertThatThrownBy(() -> inStatus(ServiceOrderStatus.RECEIVED).id(null).build())
			.isInstanceOf(DomainException.class)
			.hasMessage("O identificador da OS é obrigatório.");
		assertThatThrownBy(() -> inStatus(ServiceOrderStatus.RECEIVED).status(null).build())
			.isInstanceOf(DomainException.class)
			.hasMessage("O status da OS é obrigatório.");
	}

	// Estados válidos

	@ParameterizedTest
	@EnumSource(ServiceOrderStatus.class)
	void shouldAcceptAConsistentOrderInEveryStatus(ServiceOrderStatus status) {
		ServiceOrder order = inStatus(status).version(3L).build();

		assertThat(order.getStatus()).isEqualTo(status);
		assertThat(order.getVersion()).isEqualTo(3L);
	}

	@ParameterizedTest
	@EnumSource(value = ServiceOrderStatus.class, names = { "FINISHED", "DELIVERED" })
	void shouldAcceptAFinishedOrderWithRejectedQuoteAndNoExecution(ServiceOrderStatus status) {
		ServiceOrder order = inStatus(status, QuoteStatus.REJECTED).build();

		assertThat(order.getQuote()).get().extracting(Quote::getStatus).isEqualTo(QuoteStatus.REJECTED);
		assertThat(order.getExecutionStartedAt()).isNull();
		assertThat(order.getExecutionFinishedAt()).isNull();
		assertThat(order.getInventoryItems()).allMatch(item -> item.getUsageStatus() == InventoryItemUsageStatus.RELEASED);
	}

	@ParameterizedTest
	@EnumSource(value = QuoteStatus.class, names = { "APPROVED", "REJECTED" })
	void shouldAcceptADecidedQuoteWhileAwaitingApproval(QuoteStatus decision) {
		ServiceOrder order = inStatus(ServiceOrderStatus.AWAITING_APPROVAL).quoteStatus(decision).build();

		assertThat(order.getStatus()).isEqualTo(ServiceOrderStatus.AWAITING_APPROVAL);
		assertThat(order.getQuote()).get().extracting(Quote::getStatus).isEqualTo(decision);
	}

	@Test
	void shouldAcceptReleasedReservationsAfterTheQuoteIsRejected() {
		ServiceOrderTestBuilder builder = inStatus(ServiceOrderStatus.AWAITING_APPROVAL);
		builder.inventoryItems(builder.inventoryItems().stream().map(ServiceOrderTestBuilder::releasedItem).toList())
			.quoteStatus(QuoteStatus.REJECTED);

		assertThat(builder.build().getInventoryItems()).noneMatch(ServiceOrderInventoryItem::isReserved);
	}

	@Test
	void shouldSeparateRequestedAndUnrequestedRepairJobs() {
		ServiceOrder order = inStatus(ServiceOrderStatus.IN_DIAGNOSIS).build();

		assertThat(order.getRequestedRepairJobs()).extracting(ServiceOrderRepairJob::getName)
			.containsExactly("Troca de óleo");
		assertThat(order.getUnrequestedRepairJobs()).extracting(ServiceOrderRepairJob::getName)
			.containsExactly("Alinhamento");
	}

	@Test
	void shouldNotExposeItsListsForChange() {
		ServiceOrderTestBuilder builder = inStatus(ServiceOrderStatus.IN_DIAGNOSIS);
		List<ServiceOrderRepairJob> jobs = new ArrayList<>(builder.repairJobs());
		ServiceOrder order = builder.repairJobs(jobs).build();

		jobs.clear();

		assertThat(order.getRepairJobs()).hasSize(2);
		assertThatThrownBy(() -> order.getRepairJobs().clear()).isInstanceOf(UnsupportedOperationException.class);
		assertThatThrownBy(() -> order.getRequestedRepairJobs().clear())
			.isInstanceOf(UnsupportedOperationException.class);
		assertThatThrownBy(() -> order.getUnrequestedRepairJobs().clear())
			.isInstanceOf(UnsupportedOperationException.class);
		assertThatThrownBy(() -> order.getInventoryItems().clear()).isInstanceOf(UnsupportedOperationException.class);
	}

	@Test
	void shouldBeEqualById() {
		UUID id = UUID.randomUUID();

		assertThat(inStatus(ServiceOrderStatus.RECEIVED).id(id).build())
			.isEqualTo(inStatus(ServiceOrderStatus.IN_DIAGNOSIS).id(id).build())
			.hasSameHashCodeAs(inStatus(ServiceOrderStatus.RECEIVED).id(id).build());
	}

	// Recebida

	@Test
	void shouldNotHaveAMechanicWhileReceived() {
		assertThatThrownBy(() -> inStatus(ServiceOrderStatus.RECEIVED).mechanicId(UUID.randomUUID()).build())
			.isInstanceOf(DomainException.class)
			.hasMessage("Uma OS recebida ainda não tem mecânico responsável.");
	}

	@Test
	void shouldNotHaveRepairJobsWhileReceived() {
		assertThatThrownBy(() -> inStatus(ServiceOrderStatus.RECEIVED)
			.repairJobs(List.of(repairJob(true, "Troca de óleo", "120", 1)))
			.build())
			.isInstanceOf(DomainException.class)
			.hasMessage("Uma OS recebida ainda não tem serviços: eles são incluídos no diagnóstico.");
	}

	@Test
	void shouldNotHaveInventoryItemsWhileReceived() {
		assertThatThrownBy(() -> inStatus(ServiceOrderStatus.RECEIVED)
			.inventoryItems(List.of(reservedItem("Filtro", "30", "1")))
			.build())
			.isInstanceOf(DomainException.class)
			.hasMessage("Uma OS recebida ainda não tem peças/insumos: eles são incluídos no diagnóstico.");
	}

	@Test
	void shouldNotHaveADiagnosisStartWhileReceived() {
		assertThatThrownBy(() -> inStatus(ServiceOrderStatus.RECEIVED).diagnosisStartedAt(at(1)).build())
			.isInstanceOf(DomainException.class)
			.hasMessage("A OS não pode ter a data do início do diagnóstico neste status.");
	}

	@Test
	void shouldNotExistWithoutItemLists() {
		assertThatThrownBy(() -> inStatus(ServiceOrderStatus.RECEIVED).repairJobs(null).build())
			.isInstanceOf(DomainException.class)
			.hasMessage("A lista de serviços da OS é obrigatória.");
		assertThatThrownBy(() -> inStatus(ServiceOrderStatus.RECEIVED).inventoryItems(null).build())
			.isInstanceOf(DomainException.class)
			.hasMessage("A lista de peças/insumos da OS é obrigatória.");
	}

	// Em diagnóstico

	@Test
	void shouldNotStartDiagnosisWithoutAMechanic() {
		assertThatThrownBy(() -> inStatus(ServiceOrderStatus.IN_DIAGNOSIS).mechanicId(null).build())
			.isInstanceOf(DomainException.class)
			.hasMessage("O mecânico responsável é obrigatório a partir do início do diagnóstico.");
	}

	@Test
	void shouldNotBeInDiagnosisWithoutTheDiagnosisStart() {
		assertThatThrownBy(() -> inStatus(ServiceOrderStatus.IN_DIAGNOSIS).diagnosisStartedAt(null).build())
			.isInstanceOf(DomainException.class)
			.hasMessage("A data do início do diagnóstico é obrigatória neste status da OS.");
	}

	@Test
	void shouldNotHaveAQuoteWhileInDiagnosis() {
		assertThatThrownBy(() -> inStatus(ServiceOrderStatus.IN_DIAGNOSIS).quoteStatus(QuoteStatus.PENDING).build())
			.isInstanceOf(DomainException.class)
			.hasMessage("O orçamento só existe depois do fim do diagnóstico.");
	}

	@Test
	void shouldNotAddTheSameRepairJobTwice() {
		ServiceOrderRepairJob job = repairJob(true, "Troca de óleo", "120", 1);
		ServiceOrderRepairJob sameCatalogJob = new ServiceOrderRepairJob(UUID.randomUUID(), job.getRepairJobId(),
				"Troca de óleo", job.getUnitPrice(), 1, false, at(1));

		assertThatThrownBy(
				() -> inStatus(ServiceOrderStatus.IN_DIAGNOSIS).repairJobs(List.of(job, sameCatalogJob)).build())
			.isInstanceOf(DomainException.class)
			.hasMessage("O mesmo serviço do catálogo aparece mais de uma vez na OS.");
		assertThatThrownBy(() -> inStatus(ServiceOrderStatus.IN_DIAGNOSIS).repairJobs(List.of(job, job)).build())
			.isInstanceOf(DomainException.class)
			.hasMessage("O mesmo serviço aparece mais de uma vez na OS.");
	}

	@Test
	void shouldNotAddTheSameInventoryItemTwice() {
		ServiceOrderInventoryItem item = reservedItem("Filtro", "30", "1");
		ServiceOrderInventoryItem sameStockItem = new ServiceOrderInventoryItem(UUID.randomUUID(),
				item.getInventoryItemId(), "Filtro", item.getUnitPrice(), Quantity.of(2), null,
				InventoryItemUsageStatus.RESERVED, at(1), null);

		assertThatThrownBy(() -> inStatus(ServiceOrderStatus.IN_DIAGNOSIS)
			.inventoryItems(List.of(item, sameStockItem))
			.build())
			.isInstanceOf(DomainException.class)
			.hasMessage("A mesma peça/insumo do estoque aparece mais de uma vez na OS.");
		assertThatThrownBy(
				() -> inStatus(ServiceOrderStatus.IN_DIAGNOSIS).inventoryItems(List.of(item, item)).build())
			.isInstanceOf(DomainException.class)
			.hasMessage("A mesma peça/insumo aparece mais de uma vez na OS.");
	}

	@Test
	void shouldNotHaveEmptyItems() {
		List<ServiceOrderRepairJob> jobs = new ArrayList<>();
		jobs.add(null);
		List<ServiceOrderInventoryItem> items = new ArrayList<>();
		items.add(null);

		assertThatThrownBy(() -> inStatus(ServiceOrderStatus.IN_DIAGNOSIS).repairJobs(jobs).build())
			.isInstanceOf(DomainException.class)
			.hasMessage("A OS não pode ter itens vazios.");
		assertThatThrownBy(() -> inStatus(ServiceOrderStatus.IN_DIAGNOSIS).inventoryItems(items).build())
			.isInstanceOf(DomainException.class)
			.hasMessage("A OS não pode ter itens vazios.");
	}

	@Test
	void shouldKeepInventoryItemsReservedDuringDiagnosis() {
		ServiceOrderTestBuilder builder = inStatus(ServiceOrderStatus.IN_DIAGNOSIS);
		builder.inventoryItems(builder.inventoryItems().stream().map(ServiceOrderTestBuilder::releasedItem).toList());

		assertThatThrownBy(builder::build).isInstanceOf(DomainException.class)
			.hasMessage("As peças/insumos ficam reservados até o cliente decidir o orçamento.");
	}

	// Aguardando aprovação

	@Test
	void shouldNotAwaitApprovalWithoutAQuote() {
		assertThatThrownBy(() -> inStatus(ServiceOrderStatus.AWAITING_APPROVAL).quoteStatus(null).build())
			.isInstanceOf(DomainException.class)
			.hasMessage("O orçamento é obrigatório a partir do fim do diagnóstico.");
	}

	@Test
	void shouldNotAwaitApprovalWithoutTheDiagnosisEnd() {
		assertThatThrownBy(() -> inStatus(ServiceOrderStatus.AWAITING_APPROVAL).diagnosisFinishedAt(null).build())
			.isInstanceOf(DomainException.class)
			.hasMessage("A data do fim do diagnóstico é obrigatória neste status da OS.");
	}

	@Test
	void shouldNotHaveAQuoteOfAnotherOrder() {
		ServiceOrderTestBuilder builder = inStatus(ServiceOrderStatus.AWAITING_APPROVAL);
		Quote quote = builder.generatedQuote(QuoteStatus.PENDING);
		Quote otherOrderQuote = new Quote(UUID.randomUUID(), quote.getServicesTotal(), quote.getPartsTotal(),
				QuoteStatus.PENDING, at(2), null);

		assertThatThrownBy(() -> builder.quote(otherOrderQuote).build()).isInstanceOf(DomainException.class)
			.hasMessage("O orçamento pertence a outra OS.");
	}

	@Test
	void shouldNotHaveAQuoteWhoseServicesTotalDiffersFromTheRepairJobs() {
		ServiceOrderTestBuilder builder = inStatus(ServiceOrderStatus.AWAITING_APPROVAL).id(UUID.randomUUID());
		Quote quote = builder.generatedQuote(QuoteStatus.PENDING);
		Quote wrong = new Quote(quote.getServiceOrderId(), quote.getServicesTotal().plus(Money.of(BigDecimal.ONE)),
				quote.getPartsTotal(), QuoteStatus.PENDING, at(2), null);

		assertThatThrownBy(() -> builder.quote(wrong).build()).isInstanceOf(DomainException.class)
			.hasMessage("O total dos serviços do orçamento não confere com os serviços da OS.");
	}

	@Test
	void shouldNotHaveAQuoteWhosePartsTotalDiffersFromTheInventoryItems() {
		ServiceOrderTestBuilder builder = inStatus(ServiceOrderStatus.AWAITING_APPROVAL);
		Quote quote = builder.generatedQuote(QuoteStatus.PENDING);
		Quote wrong = new Quote(quote.getServiceOrderId(), quote.getServicesTotal(),
				quote.getPartsTotal().plus(Money.of(BigDecimal.ONE)), QuoteStatus.PENDING, at(2), null);

		assertThatThrownBy(() -> builder.quote(wrong).build()).isInstanceOf(DomainException.class)
			.hasMessage("O total das peças/insumos do orçamento não confere com as peças/insumos da OS.");
	}

	@Test
	void shouldGenerateAQuoteWithTheTotalsOfTheItems() {
		ServiceOrder order = inStatus(ServiceOrderStatus.AWAITING_APPROVAL).build();
		Quote quote = order.getQuote().orElseThrow();

		// 120 × 1 + 80 × 2 = 280; 45,50 × 4,5 = 204,75
		assertThat(quote.getServicesTotal()).isEqualTo(Money.of(new BigDecimal("280")));
		assertThat(quote.getPartsTotal()).isEqualTo(Money.of(new BigDecimal("204.75")));
		assertThat(quote.getTotalAmount()).isEqualTo(Money.of(new BigDecimal("484.75")));
	}

	@Test
	void shouldAcceptAQuoteWithoutItems() {
		ServiceOrder order = inStatus(ServiceOrderStatus.AWAITING_APPROVAL).repairJobs(List.of())
			.inventoryItems(List.of())
			.build();

		assertThat(order.getQuote().orElseThrow().getTotalAmount()).isEqualTo(Money.of(BigDecimal.ZERO));
	}

	// Em execução

	@ParameterizedTest
	@EnumSource(value = QuoteStatus.class, names = { "PENDING", "REJECTED" })
	void shouldNotBeInProgressWithoutAnApprovedQuote(QuoteStatus quoteStatus) {
		assertThatThrownBy(() -> inStatus(ServiceOrderStatus.IN_PROGRESS).quoteStatus(quoteStatus).build())
			.isInstanceOf(DomainException.class)
			.hasMessage("Uma OS em execução precisa ter o orçamento aprovado.");
	}

	@Test
	void shouldNotBeInProgressWithoutTheExecutionStart() {
		assertThatThrownBy(() -> inStatus(ServiceOrderStatus.IN_PROGRESS).executionStartedAt(null).build())
			.isInstanceOf(DomainException.class)
			.hasMessage("A data do início da execução é obrigatória neste status da OS.");
	}

	@Test
	void shouldNotHaveTheExecutionEndWhileInProgress() {
		assertThatThrownBy(() -> inStatus(ServiceOrderStatus.IN_PROGRESS).executionFinishedAt(at(5)).build())
			.isInstanceOf(DomainException.class)
			.hasMessage("A OS não pode ter a data do fim da execução neste status.");
	}

	@Test
	void shouldNotStartExecutionWhileAwaitingApproval() {
		assertThatThrownBy(() -> inStatus(ServiceOrderStatus.AWAITING_APPROVAL).quoteStatus(QuoteStatus.APPROVED)
			.executionStartedAt(at(4))
			.build())
			.isInstanceOf(DomainException.class)
			.hasMessage("A OS não pode ter a data do início da execução neste status.");
	}

	@Test
	void shouldAcceptUsedAndReleasedItemsDuringExecution() {
		ServiceOrderTestBuilder builder = inStatus(ServiceOrderStatus.IN_PROGRESS);
		ServiceOrderInventoryItem used = ServiceOrderTestBuilder.usedItem(builder.inventoryItems().getFirst());

		assertThat(builder.inventoryItems(List.of(used)).build().getInventoryItems()).containsExactly(used);
	}

	@Test
	void shouldNotUseAnItemBeforeTheExecutionStarts() {
		ServiceOrderTestBuilder builder = inStatus(ServiceOrderStatus.AWAITING_APPROVAL).quoteStatus(QuoteStatus.APPROVED);
		ServiceOrderInventoryItem used = ServiceOrderTestBuilder.usedItem(builder.inventoryItems().getFirst());

		assertThatThrownBy(() -> builder.inventoryItems(List.of(used)).build()).isInstanceOf(DomainException.class)
			.hasMessage("Uma peça/insumo só é utilizada depois do início da execução.");
	}

	// Finalizada e entregue

	@Test
	void shouldNotFinishWithAPendingQuote() {
		assertThatThrownBy(() -> inStatus(ServiceOrderStatus.FINISHED).quoteStatus(QuoteStatus.PENDING).build())
			.isInstanceOf(DomainException.class)
			.hasMessage("Uma OS finalizada precisa ter o orçamento aprovado ou reprovado.");
	}

	@Test
	void shouldNotFinishWithoutTheFinishDate() {
		assertThatThrownBy(() -> inStatus(ServiceOrderStatus.FINISHED).finishedAt(null).build())
			.isInstanceOf(DomainException.class)
			.hasMessage("A data da finalização é obrigatória neste status da OS.");
	}

	@Test
	void shouldNotFinishAnApprovedOrderWithoutTheExecutionEnd() {
		assertThatThrownBy(() -> inStatus(ServiceOrderStatus.FINISHED).executionFinishedAt(null).build())
			.isInstanceOf(DomainException.class)
			.hasMessage("A data do fim da execução é obrigatória neste status da OS.");
	}

	@Test
	void shouldNotExecuteARejectedOrder() {
		assertThatThrownBy(() -> inStatus(ServiceOrderStatus.FINISHED, QuoteStatus.REJECTED).executionStartedAt(at(4))
			.build())
			.isInstanceOf(DomainException.class)
			.hasMessage("A OS não pode ter a data do início da execução neste status.");
	}

	@Test
	void shouldReleaseEveryReservationBeforeFinishingARejectedOrder() {
		ServiceOrderTestBuilder builder = inStatus(ServiceOrderStatus.FINISHED, QuoteStatus.REJECTED);
		builder.inventoryItems(List.of(reservedItem("Filtro", "30", "1")));
		builder.quote(builder.generatedQuote(QuoteStatus.REJECTED));

		assertThatThrownBy(builder::build).isInstanceOf(DomainException.class)
			.hasMessage("Com o orçamento reprovado, todas as reservas da OS são liberadas antes da finalização.");
	}

	@ParameterizedTest
	@EnumSource(value = ServiceOrderStatus.class, names = { "FINISHED", "DELIVERED" })
	void shouldNotKeepAnyReservationAfterTheExecutionIsFinished(ServiceOrderStatus status) {
		ServiceOrderTestBuilder builder = inStatus(status);
		builder.inventoryItems(List.of(reservedItem("Filtro", "30", "1")));
		builder.quote(builder.generatedQuote(QuoteStatus.APPROVED));

		assertThatThrownBy(builder::build).isInstanceOf(DomainException.class)
			.hasMessage("Uma OS finalizada não tem peças/insumos reservados: cada um foi utilizado ou liberado.");
	}

	@Test
	void shouldAcceptAFinishedOrderWithUsedAndReleasedItems() {
		ServiceOrderTestBuilder builder = inStatus(ServiceOrderStatus.FINISHED);
		ServiceOrderInventoryItem released = ServiceOrderTestBuilder.releasedItem(reservedItem("Filtro", "30", "1"));
		List<ServiceOrderInventoryItem> items = List.of(builder.inventoryItems().getFirst(), released);
		builder.inventoryItems(items);
		builder.quote(builder.generatedQuote(QuoteStatus.APPROVED));

		assertThat(builder.build().getInventoryItems()).containsExactlyElementsOf(items);
	}

	@Test
	void shouldNotBeDeliveredWithoutTheDeliveryDate() {
		assertThatThrownBy(() -> inStatus(ServiceOrderStatus.DELIVERED).deliveredAt(null).build())
			.isInstanceOf(DomainException.class)
			.hasMessage("A data da entrega é obrigatória neste status da OS.");
	}

	@Test
	void shouldNotHaveTheDeliveryDateBeforeDelivery() {
		assertThatThrownBy(() -> inStatus(ServiceOrderStatus.FINISHED).deliveredAt(at(7)).build())
			.isInstanceOf(DomainException.class)
			.hasMessage("A OS não pode ter a data da entrega neste status.");
	}

	// Datas

	@Test
	void shouldNotHaveMilestonesOutOfOrder() {
		Instant beforeOpening = at(0).minusSeconds(1);

		assertThatThrownBy(() -> inStatus(ServiceOrderStatus.IN_DIAGNOSIS).diagnosisStartedAt(beforeOpening).build())
			.isInstanceOf(DomainException.class)
			.hasMessage("As datas da OS devem seguir a ordem do fluxo.");
		assertThatThrownBy(() -> inStatus(ServiceOrderStatus.DELIVERED).deliveredAt(at(5)).build())
			.isInstanceOf(DomainException.class)
			.hasMessage("As datas da OS devem seguir a ordem do fluxo.");
	}

	@Test
	void shouldAcceptMilestonesAtTheSameInstant() {
		assertThat(inStatus(ServiceOrderStatus.IN_DIAGNOSIS).diagnosisStartedAt(at(0)).build().getDiagnosisStartedAt())
			.isEqualTo(at(0));
	}

	// Histórico de status

	@Test
	void shouldKeepOneTransitionPerStatusReachedOnTheApprovedPath() {
		ServiceOrder delivered = inStatus(ServiceOrderStatus.DELIVERED).build();

		assertThat(delivered.getStatusHistory()).extracting(ServiceOrderStatusChange::getFromStatus,
				ServiceOrderStatusChange::getToStatus, ServiceOrderStatusChange::getChangedAt)
			.containsExactly(tuple(null, ServiceOrderStatus.RECEIVED, at(0)),
					tuple(ServiceOrderStatus.RECEIVED, ServiceOrderStatus.IN_DIAGNOSIS, at(1)),
					tuple(ServiceOrderStatus.IN_DIAGNOSIS, ServiceOrderStatus.AWAITING_APPROVAL, at(2)),
					tuple(ServiceOrderStatus.AWAITING_APPROVAL, ServiceOrderStatus.IN_PROGRESS, at(4)),
					tuple(ServiceOrderStatus.IN_PROGRESS, ServiceOrderStatus.FINISHED, at(6)),
					tuple(ServiceOrderStatus.FINISHED, ServiceOrderStatus.DELIVERED, at(7)));
	}

	@Test
	void shouldSkipTheExecutionInTheHistoryOfARejectedOrderFinishedByTheCustomer() {
		ServiceOrder delivered = inStatus(ServiceOrderStatus.DELIVERED, QuoteStatus.REJECTED).build();

		assertThat(delivered.getStatusHistory()).extracting(ServiceOrderStatusChange::getFromStatus,
				ServiceOrderStatusChange::getToStatus, ServiceOrderStatusChange::getChangedBy)
			.containsExactly(tuple(null, ServiceOrderStatus.RECEIVED, delivered.getStatusHistory().get(0).getChangedBy()),
					tuple(ServiceOrderStatus.RECEIVED, ServiceOrderStatus.IN_DIAGNOSIS, delivered.getMechanicId()),
					tuple(ServiceOrderStatus.IN_DIAGNOSIS, ServiceOrderStatus.AWAITING_APPROVAL,
							delivered.getMechanicId()),
					tuple(ServiceOrderStatus.AWAITING_APPROVAL, ServiceOrderStatus.FINISHED, null),
					tuple(ServiceOrderStatus.FINISHED, ServiceOrderStatus.DELIVERED, delivered.getMechanicId()));
	}

	@Test
	void shouldKeepTheHistoryInTheOrderOfTheFlowWhateverOrderItComesIn() {
		ServiceOrderTestBuilder builder = inStatus(ServiceOrderStatus.AWAITING_APPROVAL);
		List<ServiceOrderStatusChange> reversed = new ArrayList<>(
				builder.historyFromMilestones(builder.generatedQuote(QuoteStatus.PENDING)));
		Collections.reverse(reversed);

		assertThat(builder.statusHistory(reversed).build().getStatusHistory())
			.extracting(ServiceOrderStatusChange::getToStatus)
			.containsExactly(ServiceOrderStatus.RECEIVED, ServiceOrderStatus.IN_DIAGNOSIS,
					ServiceOrderStatus.AWAITING_APPROVAL);
	}

	@Test
	void shouldNotExposeTheHistoryForChange() {
		List<ServiceOrderStatusChange> history = inStatus(ServiceOrderStatus.IN_DIAGNOSIS).build().getStatusHistory();

		assertThatThrownBy(() -> history.add(ServiceOrderStatusChange.opening(at(0), OPENED_BY)))
			.isInstanceOf(UnsupportedOperationException.class);
	}

	@Test
	void shouldNotExistWithoutAHistory() {
		assertThatThrownBy(() -> inStatus(ServiceOrderStatus.RECEIVED).statusHistory(null).build())
			.isInstanceOf(DomainException.class)
			.hasMessage("O histórico de status da OS é obrigatório.");
	}

	@Test
	void shouldHaveATransitionForEveryStatusReached() {
		ServiceOrderTestBuilder builder = inStatus(ServiceOrderStatus.AWAITING_APPROVAL);
		List<ServiceOrderStatusChange> withoutTheLast = builder
			.historyFromMilestones(builder.generatedQuote(QuoteStatus.PENDING))
			.subList(0, 2);

		assertThatThrownBy(() -> builder.statusHistory(withoutTheLast).build()).isInstanceOf(DomainException.class)
			.hasMessage("O histórico de status da OS deve ter uma transição para cada status alcançado.");
		assertThatThrownBy(() -> inStatus(ServiceOrderStatus.RECEIVED).statusHistory(List.of()).build())
			.isInstanceOf(DomainException.class)
			.hasMessage("O histórico de status da OS deve ter uma transição para cada status alcançado.");
	}

	@Test
	void shouldNotHaveATransitionToAStatusNotReached() {
		List<ServiceOrderStatusChange> history = List.of(ServiceOrderStatusChange.opening(at(0), OPENED_BY),
				new ServiceOrderStatusChange(UUID.randomUUID(), ServiceOrderStatus.RECEIVED,
						ServiceOrderStatus.IN_DIAGNOSIS, at(1), OPENED_BY));

		assertThatThrownBy(() -> inStatus(ServiceOrderStatus.RECEIVED).statusHistory(history).build())
			.isInstanceOf(DomainException.class)
			.hasMessage("O histórico de status da OS deve ter uma transição para cada status alcançado.");
	}

	@Test
	void shouldNotRepeatATransition() {
		ServiceOrderStatusChange opening = ServiceOrderStatusChange.opening(at(0), OPENED_BY);

		assertThatThrownBy(() -> inStatus(ServiceOrderStatus.RECEIVED).statusHistory(List.of(opening, opening)).build())
			.isInstanceOf(DomainException.class)
			.hasMessage("A mesma transição aparece mais de uma vez no histórico de status da OS.");
	}

	@Test
	void shouldStartEachTransitionFromThePreviousStatus() {
		UUID mechanicId = UUID.randomUUID();
		List<ServiceOrderStatusChange> skipping = List.of(ServiceOrderStatusChange.opening(at(0), OPENED_BY),
				new ServiceOrderStatusChange(UUID.randomUUID(), ServiceOrderStatus.RECEIVED,
						ServiceOrderStatus.IN_DIAGNOSIS, at(1), mechanicId),
				new ServiceOrderStatusChange(UUID.randomUUID(), ServiceOrderStatus.RECEIVED,
						ServiceOrderStatus.AWAITING_APPROVAL, at(2), mechanicId));

		assertThatThrownBy(
				() -> inStatus(ServiceOrderStatus.AWAITING_APPROVAL).mechanicId(mechanicId).statusHistory(skipping).build())
			.isInstanceOf(DomainException.class)
			.hasMessage("Cada transição do histórico deve partir do status anterior da OS.");
	}

	@Test
	void shouldDateEachTransitionWithTheMilestoneOfItsStatus() {
		UUID mechanicId = UUID.randomUUID();
		List<ServiceOrderStatusChange> otherDate = List.of(ServiceOrderStatusChange.opening(at(0), OPENED_BY),
				new ServiceOrderStatusChange(UUID.randomUUID(), ServiceOrderStatus.RECEIVED,
						ServiceOrderStatus.IN_DIAGNOSIS, at(3), mechanicId));

		assertThatThrownBy(
				() -> inStatus(ServiceOrderStatus.IN_DIAGNOSIS).mechanicId(mechanicId).statusHistory(otherDate).build())
			.isInstanceOf(DomainException.class)
			.hasMessage("A transição para Em diagnóstico deve ter a mesma data do marco desse status na OS.");
	}

	@Test
	void shouldRequireTheEmployeeOfEveryTransitionMadeByAnEmployee() {
		List<ServiceOrderStatusChange> withoutEmployee = List.of(ServiceOrderStatusChange.opening(at(0), OPENED_BY),
				new ServiceOrderStatusChange(UUID.randomUUID(), ServiceOrderStatus.RECEIVED,
						ServiceOrderStatus.IN_DIAGNOSIS, at(1), null));

		assertThatThrownBy(() -> inStatus(ServiceOrderStatus.IN_DIAGNOSIS).statusHistory(withoutEmployee).build())
			.isInstanceOf(DomainException.class)
			.hasMessage("O funcionário que levou a OS ao status Em diagnóstico é obrigatório no histórico.");
	}

	@Test
	void shouldNotHaveAnEmployeeOnTheRejectionMadeByTheCustomer() {
		ServiceOrderTestBuilder builder = inStatus(ServiceOrderStatus.FINISHED, QuoteStatus.REJECTED);
		List<ServiceOrderStatusChange> history = builder
			.historyFromMilestones(builder.generatedQuote(QuoteStatus.REJECTED))
			.stream()
			.map(change -> change.getToStatus() != ServiceOrderStatus.FINISHED ? change
					: new ServiceOrderStatusChange(change.getId(), change.getFromStatus(), change.getToStatus(),
							change.getChangedAt(), UUID.randomUUID()))
			.toList();

		assertThatThrownBy(() -> builder.statusHistory(history).build()).isInstanceOf(DomainException.class)
			.hasMessage("A finalização pela reprovação do orçamento é feita pelo cliente e não tem funcionário.");
	}

}
