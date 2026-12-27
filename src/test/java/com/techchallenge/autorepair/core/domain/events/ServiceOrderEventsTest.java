package com.techchallenge.autorepair.core.domain.events;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;

import com.techchallenge.autorepair.core.domain.base.events.DomainEvent;
import com.techchallenge.autorepair.core.domain.enums.ServiceOrderStatus;
import com.techchallenge.autorepair.core.domain.valueobjects.Money;
import com.techchallenge.autorepair.core.domain.valueobjects.Quantity;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.Named;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

class ServiceOrderEventsTest {

	private static final UUID ORDER = UUID.randomUUID();
	private static final UUID OTHER = UUID.randomUUID();
	private static final UUID EMPLOYEE = UUID.randomUUID();
	private static final Instant AT = Instant.parse("2026-12-19T13:00:00Z");
	private static final Quantity QUANTITY = Quantity.of(new BigDecimal("4.5"));
	private static final Money TOTAL = Money.of(new BigDecimal("484.75"));

	/** Um evento válido de cada tipo publicado pelos comandos da OS. */
	static List<DomainEvent> everyEvent() {
		return List.of(new ServiceOrderOpened(ORDER, OTHER, OTHER, EMPLOYEE, AT),
				new RequestedRepairJobAdded(ORDER, OTHER, 1, EMPLOYEE, AT),
				new UnrequestedRepairJobAdded(ORDER, OTHER, 1, EMPLOYEE, AT),
				new InventoryItemReserved(ORDER, OTHER, QUANTITY, EMPLOYEE, AT),
				new InventoryItemReservationReleased(ORDER, OTHER, QUANTITY, AT),
				new InventoryItemUsed(ORDER, OTHER, QUANTITY, EMPLOYEE, AT),
				new DiagnosisFinished(ORDER, EMPLOYEE, AT), new QuoteGenerated(ORDER, TOTAL, AT),
				new QuoteApproved(ORDER, AT), new QuoteRejected(ORDER, AT), new ExecutionStarted(ORDER, EMPLOYEE, AT),
				new ExecutionFinished(ORDER, EMPLOYEE, AT), new VehicleDelivered(ORDER, EMPLOYEE, AT),
				new ServiceOrderStatusChanged(ORDER, ServiceOrderStatus.FINISHED, ServiceOrderStatus.DELIVERED,
						EMPLOYEE, AT));
	}

	@ParameterizedTest
	@MethodSource("everyEvent")
	void shouldTellTheOrderAndTheMomentOfTheFact(DomainEvent event) {
		assertThat(event.aggregateId()).isEqualTo(ORDER);
		assertThat(event.occurredAt()).isEqualTo(AT);
	}

	/** A baixa é um fato da peça/insumo, não da OS que a causou. */
	@Test
	void shouldTellTheInventoryItemAsTheAggregateOfTheStockDeduction() {
		InventoryItemStockDeducted deducted = new InventoryItemStockDeducted(OTHER, ORDER, QUANTITY, AT);

		assertThat(deducted.aggregateId()).isEqualTo(OTHER);
		assertThat(deducted.serviceOrderId()).isEqualTo(ORDER);
		assertThat(deducted.occurredAt()).isEqualTo(AT);
	}

	@Test
	void shouldBeEqualByValue() {
		assertThat(new QuoteApproved(ORDER, AT)).isEqualTo(new QuoteApproved(ORDER, AT))
			.isNotEqualTo(new QuoteApproved(OTHER, AT));
	}

	@Test
	void shouldAcceptTheOpeningWithoutAPreviousStatusAndTheCustomerDecisionWithoutAnEmployee() {
		assertThat(new ServiceOrderStatusChanged(ORDER, null, ServiceOrderStatus.RECEIVED, EMPLOYEE, AT).fromStatus())
			.isNull();
		assertThat(new ServiceOrderStatusChanged(ORDER, ServiceOrderStatus.AWAITING_APPROVAL,
				ServiceOrderStatus.FINISHED, null, AT)
			.changedBy()).isNull();
	}

	static Stream<Arguments> eventsWithoutRequiredData() {
		return Stream.of(missing("a OS", () -> new ServiceOrderOpened(null, OTHER, OTHER, EMPLOYEE, AT)),
				missing("o cliente", () -> new ServiceOrderOpened(ORDER, null, OTHER, EMPLOYEE, AT)),
				missing("o veículo", () -> new ServiceOrderOpened(ORDER, OTHER, null, EMPLOYEE, AT)),
				missing("o funcionário", () -> new ServiceOrderOpened(ORDER, OTHER, OTHER, null, AT)),
				missing("o momento do fato", () -> new ServiceOrderOpened(ORDER, OTHER, OTHER, EMPLOYEE, null)),
				missing("a OS", () -> new RequestedRepairJobAdded(null, OTHER, 1, EMPLOYEE, AT)),
				missing("o serviço", () -> new RequestedRepairJobAdded(ORDER, null, 1, EMPLOYEE, AT)),
				missing("o funcionário", () -> new RequestedRepairJobAdded(ORDER, OTHER, 1, null, AT)),
				missing("o momento do fato", () -> new RequestedRepairJobAdded(ORDER, OTHER, 1, EMPLOYEE, null)),
				missing("a OS", () -> new UnrequestedRepairJobAdded(null, OTHER, 1, EMPLOYEE, AT)),
				missing("o serviço", () -> new UnrequestedRepairJobAdded(ORDER, null, 1, EMPLOYEE, AT)),
				missing("o funcionário", () -> new UnrequestedRepairJobAdded(ORDER, OTHER, 1, null, AT)),
				missing("o momento do fato", () -> new UnrequestedRepairJobAdded(ORDER, OTHER, 1, EMPLOYEE, null)),
				missing("a OS", () -> new InventoryItemReserved(null, OTHER, QUANTITY, EMPLOYEE, AT)),
				missing("a peça/insumo", () -> new InventoryItemReserved(ORDER, null, QUANTITY, EMPLOYEE, AT)),
				missing("a quantidade", () -> new InventoryItemReserved(ORDER, OTHER, null, EMPLOYEE, AT)),
				missing("o funcionário", () -> new InventoryItemReserved(ORDER, OTHER, QUANTITY, null, AT)),
				missing("o momento do fato", () -> new InventoryItemReserved(ORDER, OTHER, QUANTITY, EMPLOYEE, null)),
				missing("a OS", () -> new InventoryItemReservationReleased(null, OTHER, QUANTITY, AT)),
				missing("a peça/insumo", () -> new InventoryItemReservationReleased(ORDER, null, QUANTITY, AT)),
				missing("a quantidade", () -> new InventoryItemReservationReleased(ORDER, OTHER, null, AT)),
				missing("o momento do fato", () -> new InventoryItemReservationReleased(ORDER, OTHER, QUANTITY, null)),
				missing("a OS", () -> new InventoryItemUsed(null, OTHER, QUANTITY, EMPLOYEE, AT)),
				missing("a peça/insumo", () -> new InventoryItemUsed(ORDER, null, QUANTITY, EMPLOYEE, AT)),
				missing("a quantidade", () -> new InventoryItemUsed(ORDER, OTHER, null, EMPLOYEE, AT)),
				missing("o funcionário", () -> new InventoryItemUsed(ORDER, OTHER, QUANTITY, null, AT)),
				missing("o momento do fato", () -> new InventoryItemUsed(ORDER, OTHER, QUANTITY, EMPLOYEE, null)),
				missing("a peça/insumo", () -> new InventoryItemStockDeducted(null, ORDER, QUANTITY, AT)),
				missing("a OS", () -> new InventoryItemStockDeducted(OTHER, null, QUANTITY, AT)),
				missing("a quantidade", () -> new InventoryItemStockDeducted(OTHER, ORDER, null, AT)),
				missing("o momento do fato", () -> new InventoryItemStockDeducted(OTHER, ORDER, QUANTITY, null)),
				missing("a OS", () -> new DiagnosisFinished(null, EMPLOYEE, AT)),
				missing("o funcionário", () -> new DiagnosisFinished(ORDER, null, AT)),
				missing("o momento do fato", () -> new DiagnosisFinished(ORDER, EMPLOYEE, null)),
				missing("a OS", () -> new QuoteGenerated(null, TOTAL, AT)),
				missing("o valor total", () -> new QuoteGenerated(ORDER, null, AT)),
				missing("o momento do fato", () -> new QuoteGenerated(ORDER, TOTAL, null)),
				missing("a OS", () -> new QuoteApproved(null, AT)),
				missing("o momento do fato", () -> new QuoteApproved(ORDER, null)),
				missing("a OS", () -> new QuoteRejected(null, AT)),
				missing("o momento do fato", () -> new QuoteRejected(ORDER, null)),
				missing("a OS", () -> new ExecutionStarted(null, EMPLOYEE, AT)),
				missing("o funcionário", () -> new ExecutionStarted(ORDER, null, AT)),
				missing("o momento do fato", () -> new ExecutionStarted(ORDER, EMPLOYEE, null)),
				missing("a OS", () -> new ExecutionFinished(null, EMPLOYEE, AT)),
				missing("o funcionário", () -> new ExecutionFinished(ORDER, null, AT)),
				missing("o momento do fato", () -> new ExecutionFinished(ORDER, EMPLOYEE, null)),
				missing("a OS", () -> new VehicleDelivered(null, EMPLOYEE, AT)),
				missing("o funcionário", () -> new VehicleDelivered(ORDER, null, AT)),
				missing("o momento do fato", () -> new VehicleDelivered(ORDER, EMPLOYEE, null)),
				missing("a OS", () -> new ServiceOrderStatusChanged(null, null, ServiceOrderStatus.RECEIVED, EMPLOYEE,
						AT)),
				missing("o status alcançado", () -> new ServiceOrderStatusChanged(ORDER, null, null, EMPLOYEE, AT)),
				missing("o momento do fato", () -> new ServiceOrderStatusChanged(ORDER, null,
						ServiceOrderStatus.RECEIVED, EMPLOYEE, null)));
	}

	private static Arguments missing(String field, ThrowingCallable creation) {
		return Arguments.of(field, Named.of("sem " + field, creation));
	}

	/** Um evento é criado pela Application a partir de um estado válido: dado faltando é erro de programação. */
	@ParameterizedTest(name = "{1}")
	@MethodSource("eventsWithoutRequiredData")
	void shouldRequireTheDataOfTheFact(String field, ThrowingCallable creation) {
		assertThatThrownBy(creation).isInstanceOf(NullPointerException.class)
			.hasMessage("O evento de domínio exige " + field + ".");
	}

}
