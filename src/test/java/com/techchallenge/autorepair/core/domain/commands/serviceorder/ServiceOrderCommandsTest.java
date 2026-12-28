package com.techchallenge.autorepair.core.domain.commands.serviceorder;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import java.util.function.BiFunction;
import java.util.stream.Stream;

import com.techchallenge.autorepair.core.domain.base.query.pagination.Pagination;
import com.techchallenge.autorepair.core.domain.enums.DocumentType;
import com.techchallenge.autorepair.core.domain.enums.QuoteStatus;
import com.techchallenge.autorepair.core.domain.exceptions.DomainException;
import com.techchallenge.autorepair.core.domain.valueobjects.CustomerDocument;
import com.techchallenge.autorepair.core.domain.valueobjects.LicensePlate;
import com.techchallenge.autorepair.core.domain.valueobjects.Period;
import com.techchallenge.autorepair.core.domain.valueobjects.Quantity;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

/** Regras de construção dos comandos da ordem de serviço (ADR-0017, ADR-0019). */
class ServiceOrderCommandsTest {

	private static final CustomerDocument DOCUMENT = CustomerDocument.of(DocumentType.CPF, "52998224725");
	private static final LicensePlate PLATE = LicensePlate.of("ABC1D23");
	private static final UUID ORDER_ID = UUID.randomUUID();
	private static final UUID REPAIR_JOB_ID = UUID.randomUUID();
	private static final UUID EMPLOYEE_ID = UUID.randomUUID();
	/** Um token no formato gerado no e-mail: 43 caracteres base64url. */
	private static final String DECISION_TOKEN = "Ab1-_Ab1-_Ab1-_Ab1-_Ab1-_Ab1-_Ab1-_Ab1-_Ab1";

	@Nested
	class OpenServiceOrder {

		@Test
		void shouldKeepTheDocumentThePlateAndTheTrimmedNotes() {
			OpenServiceOrderCommand command = new OpenServiceOrderCommand(DOCUMENT, PLATE, "  Barulho ao frear  ",
					EMPLOYEE_ID);

			assertThat(command.customerDocument()).isEqualTo(DOCUMENT);
			assertThat(command.licensePlate()).isEqualTo(PLATE);
			assertThat(command.notes()).isEqualTo("Barulho ao frear");
			assertThat(command.employeeId()).isEqualTo(EMPLOYEE_ID);
		}

		@Test
		void shouldRequireTheEmployeeWhoOpensTheOrder() {
			assertThatThrownBy(() -> new OpenServiceOrderCommand(DOCUMENT, PLATE, null, null))
				.isInstanceOf(DomainException.class)
				.hasMessage("O funcionário que executa o comando é obrigatório.");
		}

		@ParameterizedTest
		@NullAndEmptySource
		@ValueSource(strings = "   ")
		void shouldTreatBlankNotesAsAbsent(String notes) {
			assertThat(new OpenServiceOrderCommand(DOCUMENT, PLATE, notes, EMPLOYEE_ID).notes()).isNull();
		}

		@Test
		void shouldRequireTheCustomerDocument() {
			assertThatThrownBy(() -> new OpenServiceOrderCommand(null, PLATE, null, EMPLOYEE_ID))
				.isInstanceOf(DomainException.class)
				.hasMessage("O documento do cliente é obrigatório.");
		}

		@Test
		void shouldRequireTheLicensePlate() {
			assertThatThrownBy(() -> new OpenServiceOrderCommand(DOCUMENT, null, null, EMPLOYEE_ID))
				.isInstanceOf(DomainException.class)
				.hasMessage("A placa do veículo é obrigatória.");
		}

		@Test
		void shouldLimitTheNotesLength() {
			assertThat(new OpenServiceOrderCommand(DOCUMENT, PLATE, "n".repeat(2000), EMPLOYEE_ID).notes())
				.hasSize(2000);
			assertThatThrownBy(() -> new OpenServiceOrderCommand(DOCUMENT, PLATE, "n".repeat(2001), EMPLOYEE_ID))
				.isInstanceOf(DomainException.class)
				.hasMessage("As observações da OS devem ter no máximo 2000 caracteres.");
		}

	}

	@Nested
	class AddRequestedRepairJob {

		@Test
		void shouldKeepTheOrderTheRepairJobTheQuantityAndTheEmployee() {
			AddRequestedRepairJobCommand command = AddRequestedRepairJobCommand.of(ORDER_ID, REPAIR_JOB_ID, 2,
					EMPLOYEE_ID);

			assertThat(command.serviceOrderId()).isEqualTo(ORDER_ID);
			assertThat(command.repairJobId()).isEqualTo(REPAIR_JOB_ID);
			assertThat(command.quantity()).isEqualTo(2);
			assertThat(command.employeeId()).isEqualTo(EMPLOYEE_ID);
		}

		@Test
		void shouldAddASingleRepairJobWhenTheQuantityIsAbsent() {
			assertThat(AddRequestedRepairJobCommand.of(ORDER_ID, REPAIR_JOB_ID, null, EMPLOYEE_ID).quantity())
				.isEqualTo(1);
		}

		@ParameterizedTest
		@ValueSource(ints = { 0, -1 })
		void shouldRequireAPositiveQuantity(int quantity) {
			assertThatThrownBy(() -> AddRequestedRepairJobCommand.of(ORDER_ID, REPAIR_JOB_ID, quantity, EMPLOYEE_ID))
				.isInstanceOf(DomainException.class)
				.hasMessage("A quantidade do serviço na OS deve ser maior que zero.");
			assertThatThrownBy(() -> new AddRequestedRepairJobCommand(ORDER_ID, REPAIR_JOB_ID, quantity, EMPLOYEE_ID))
				.isInstanceOf(DomainException.class)
				.hasMessage("A quantidade do serviço na OS deve ser maior que zero.");
		}

		@Test
		void shouldRequireTheIds() {
			assertThatThrownBy(() -> AddRequestedRepairJobCommand.of(null, REPAIR_JOB_ID, 1, EMPLOYEE_ID))
				.isInstanceOf(DomainException.class)
				.hasMessage("O identificador da OS é obrigatório.");
			assertThatThrownBy(() -> AddRequestedRepairJobCommand.of(ORDER_ID, null, 1, EMPLOYEE_ID))
				.isInstanceOf(DomainException.class)
				.hasMessage("O serviço do catálogo é obrigatório.");
			assertThatThrownBy(() -> AddRequestedRepairJobCommand.of(ORDER_ID, REPAIR_JOB_ID, 1, null))
				.isInstanceOf(DomainException.class)
				.hasMessage("O funcionário que executa o comando é obrigatório.");
		}

	}

	@Nested
	class AddInventoryItem {

		private static final UUID INVENTORY_ITEM_ID = UUID.randomUUID();

		@Test
		void shouldKeepTheOrderTheItemTheQuantityAndTheEmployee() {
			AddInventoryItemCommand command = new AddInventoryItemCommand(ORDER_ID, INVENTORY_ITEM_ID,
					Quantity.of(new BigDecimal("4.5")), EMPLOYEE_ID);

			assertThat(command.serviceOrderId()).isEqualTo(ORDER_ID);
			assertThat(command.inventoryItemId()).isEqualTo(INVENTORY_ITEM_ID);
			assertThat(command.quantity()).isEqualTo(Quantity.of(new BigDecimal("4.5")));
			assertThat(command.employeeId()).isEqualTo(EMPLOYEE_ID);
		}

		@Test
		void shouldRequireAQuantityGreaterThanZero() {
			assertThatThrownBy(() -> new AddInventoryItemCommand(ORDER_ID, INVENTORY_ITEM_ID, null, EMPLOYEE_ID))
				.isInstanceOf(DomainException.class)
				.hasMessage("A quantidade da peça/insumo na OS deve ser maior que zero.");
			assertThatThrownBy(
					() -> new AddInventoryItemCommand(ORDER_ID, INVENTORY_ITEM_ID, Quantity.zero(), EMPLOYEE_ID))
				.isInstanceOf(DomainException.class)
				.hasMessage("A quantidade da peça/insumo na OS deve ser maior que zero.");
		}

		@Test
		void shouldRequireTheIds() {
			Quantity one = Quantity.of(1);
			assertThatThrownBy(() -> new AddInventoryItemCommand(null, INVENTORY_ITEM_ID, one, EMPLOYEE_ID))
				.isInstanceOf(DomainException.class)
				.hasMessage("O identificador da OS é obrigatório.");
			assertThatThrownBy(() -> new AddInventoryItemCommand(ORDER_ID, null, one, EMPLOYEE_ID))
				.isInstanceOf(DomainException.class)
				.hasMessage("A peça/insumo do estoque é obrigatória.");
			assertThatThrownBy(() -> new AddInventoryItemCommand(ORDER_ID, INVENTORY_ITEM_ID, one, null))
				.isInstanceOf(DomainException.class)
				.hasMessage("O funcionário que executa o comando é obrigatório.");
		}

	}

	@Nested
	class UseInventoryItem {

		private static final UUID ORDER_ID = UUID.randomUUID();
		private static final UUID INVENTORY_ITEM_ID = UUID.randomUUID();
		private static final UUID EMPLOYEE_ID = UUID.randomUUID();

		@Test
		void shouldKeepTheOrderTheItemTheUsedQuantityAndTheEmployee() {
			Quantity used = Quantity.of(new BigDecimal("4.5"));

			UseInventoryItemCommand command = new UseInventoryItemCommand(ORDER_ID, INVENTORY_ITEM_ID, used,
					EMPLOYEE_ID);

			assertThat(command.serviceOrderId()).isEqualTo(ORDER_ID);
			assertThat(command.inventoryItemId()).isEqualTo(INVENTORY_ITEM_ID);
			assertThat(command.usedQuantity()).isEqualTo(used);
			assertThat(command.employeeId()).isEqualTo(EMPLOYEE_ID);
		}

		@Test
		void shouldRequireAUsedQuantityGreaterThanZero() {
			assertThatThrownBy(() -> new UseInventoryItemCommand(ORDER_ID, INVENTORY_ITEM_ID, null, EMPLOYEE_ID))
				.isInstanceOf(DomainException.class)
				.hasMessage("A quantidade usada da peça/insumo deve ser maior que zero.");
			assertThatThrownBy(
					() -> new UseInventoryItemCommand(ORDER_ID, INVENTORY_ITEM_ID, Quantity.zero(), EMPLOYEE_ID))
				.isInstanceOf(DomainException.class)
				.hasMessage("A quantidade usada da peça/insumo deve ser maior que zero.");
		}

		@Test
		void shouldRequireTheIds() {
			Quantity one = Quantity.of(1);
			assertThatThrownBy(() -> new UseInventoryItemCommand(null, INVENTORY_ITEM_ID, one, EMPLOYEE_ID))
				.isInstanceOf(DomainException.class)
				.hasMessage("O identificador da OS é obrigatório.");
			assertThatThrownBy(() -> new UseInventoryItemCommand(ORDER_ID, null, one, EMPLOYEE_ID))
				.isInstanceOf(DomainException.class)
				.hasMessage("A peça/insumo do estoque é obrigatória.");
			assertThatThrownBy(() -> new UseInventoryItemCommand(ORDER_ID, INVENTORY_ITEM_ID, one, null))
				.isInstanceOf(DomainException.class)
				.hasMessage("O funcionário que executa o comando é obrigatório.");
		}

	}

	@Nested
	class ReleaseInventoryItemReservation {

		private static final UUID ORDER_ID = UUID.randomUUID();
		private static final UUID INVENTORY_ITEM_ID = UUID.randomUUID();
		private static final UUID EMPLOYEE_ID = UUID.randomUUID();

		@Test
		void shouldKeepTheOrderTheItemAndTheEmployee() {
			ReleaseInventoryItemReservationCommand command = new ReleaseInventoryItemReservationCommand(ORDER_ID,
					INVENTORY_ITEM_ID, EMPLOYEE_ID);

			assertThat(command.serviceOrderId()).isEqualTo(ORDER_ID);
			assertThat(command.inventoryItemId()).isEqualTo(INVENTORY_ITEM_ID);
			assertThat(command.employeeId()).isEqualTo(EMPLOYEE_ID);
		}

		@Test
		void shouldRequireTheIds() {
			assertThatThrownBy(() -> new ReleaseInventoryItemReservationCommand(null, INVENTORY_ITEM_ID, EMPLOYEE_ID))
				.isInstanceOf(DomainException.class)
				.hasMessage("O identificador da OS é obrigatório.");
			assertThatThrownBy(() -> new ReleaseInventoryItemReservationCommand(ORDER_ID, null, EMPLOYEE_ID))
				.isInstanceOf(DomainException.class)
				.hasMessage("A peça/insumo do estoque é obrigatória.");
			assertThatThrownBy(() -> new ReleaseInventoryItemReservationCommand(ORDER_ID, INVENTORY_ITEM_ID, null))
				.isInstanceOf(DomainException.class)
				.hasMessage("O funcionário que executa o comando é obrigatório.");
		}

	}

	/**
	 * Os comandos que só movem a OS pelo fluxo: fim do diagnóstico, início e fim da
	 * execução e entrega. Todos levam a OS e o funcionário que fica no histórico.
	 */
	@Nested
	class CommandsThatOnlyMoveTheOrder {

		static Stream<Arguments> commands() {
			return Stream.of(
					Arguments.of("FinishDiagnosis", (BiFunction<UUID, UUID, Object>) FinishDiagnosisCommand::new),
					Arguments.of("StartExecution", (BiFunction<UUID, UUID, Object>) StartExecutionCommand::new),
					Arguments.of("FinishExecution", (BiFunction<UUID, UUID, Object>) FinishExecutionCommand::new),
					Arguments.of("DeliverVehicle", (BiFunction<UUID, UUID, Object>) DeliverVehicleCommand::new));
		}

		@ParameterizedTest(name = "{0}")
		@MethodSource("commands")
		void shouldKeepTheServiceOrderAndTheEmployee(String name, BiFunction<UUID, UUID, Object> command) {
			assertThat(command.apply(ORDER_ID, EMPLOYEE_ID)).hasFieldOrPropertyWithValue("serviceOrderId", ORDER_ID)
				.hasFieldOrPropertyWithValue("employeeId", EMPLOYEE_ID);
		}

		@ParameterizedTest(name = "{0}")
		@MethodSource("commands")
		void shouldRequireTheServiceOrder(String name, BiFunction<UUID, UUID, Object> command) {
			assertThatThrownBy(() -> command.apply(null, EMPLOYEE_ID)).isInstanceOf(DomainException.class)
				.hasMessage("O identificador da OS é obrigatório.");
		}

		@ParameterizedTest(name = "{0}")
		@MethodSource("commands")
		void shouldRequireTheEmployee(String name, BiFunction<UUID, UUID, Object> command) {
			assertThatThrownBy(() -> command.apply(ORDER_ID, null)).isInstanceOf(DomainException.class)
				.hasMessage("O funcionário que executa o comando é obrigatório.");
		}

	}

	@Nested
	class ReviewQuote {

		@Test
		void shouldKeepTheDecisionToken() {
			assertThat(new ReviewQuoteCommand(DECISION_TOKEN).decisionToken()).isEqualTo(DECISION_TOKEN);
		}

		@ParameterizedTest
		@NullAndEmptySource
		@ValueSource(strings = { "curto", DECISION_TOKEN + "A", "Ab1-_Ab1-_Ab1-_Ab1-_Ab1-_Ab1-_Ab1-_Ab1-_Ab",
				"Ab1-_Ab1-_Ab1-_Ab1-_Ab1-_Ab1-_Ab1-_Ab1-_Ab=", "Ab1-_Ab1-_Ab1-_Ab1-_Ab1-_Ab1-_Ab1-_Ab1-_Ab+",
				"Ab1-_Ab1-_Ab1-_Ab1-_Ab1-_Ab1-_Ab1-_Ab1-_Ab1 " })
		void shouldRejectATokenOutsideTheGeneratedFormat(String token) {
			assertThatThrownBy(() -> new ReviewQuoteCommand(token)).isInstanceOf(DomainException.class)
				.hasMessage("Link de decisão inválido.");
		}

	}

	@Nested
	class DecideQuote {

		@ParameterizedTest
		@EnumSource(value = QuoteStatus.class, names = { "APPROVED", "REJECTED" })
		void shouldKeepTheTokenAndTheDecision(QuoteStatus decision) {
			DecideQuoteCommand command = new DecideQuoteCommand(DECISION_TOKEN, decision);

			assertThat(command.decisionToken()).isEqualTo(DECISION_TOKEN);
			assertThat(command.decision()).isEqualTo(decision);
		}

		@Test
		void shouldRejectATokenOutsideTheGeneratedFormat() {
			assertThatThrownBy(() -> new DecideQuoteCommand("token-curto", QuoteStatus.APPROVED))
				.isInstanceOf(DomainException.class)
				.hasMessage("Link de decisão inválido.");
		}

		@Test
		void shouldRequireTheDecision() {
			assertThatThrownBy(() -> new DecideQuoteCommand(DECISION_TOKEN, null)).isInstanceOf(DomainException.class)
				.hasMessage("Informe se o orçamento é aprovado ou reprovado.");
		}

		@Test
		void shouldNotAcceptPendingAsADecision() {
			assertThatThrownBy(() -> new DecideQuoteCommand(DECISION_TOKEN, QuoteStatus.PENDING))
				.isInstanceOf(DomainException.class)
				.hasMessage("Informe se o orçamento é aprovado ou reprovado.");
		}

	}

	@Nested
	class AddUnrequestedRepairJob {

		@Test
		void shouldKeepTheOrderTheRepairJobTheQuantityAndTheEmployee() {
			AddUnrequestedRepairJobCommand command = AddUnrequestedRepairJobCommand.of(ORDER_ID, REPAIR_JOB_ID, 3,
					EMPLOYEE_ID);

			assertThat(command.serviceOrderId()).isEqualTo(ORDER_ID);
			assertThat(command.repairJobId()).isEqualTo(REPAIR_JOB_ID);
			assertThat(command.quantity()).isEqualTo(3);
			assertThat(command.employeeId()).isEqualTo(EMPLOYEE_ID);
		}

		@Test
		void shouldAddASingleRepairJobWhenTheQuantityIsAbsent() {
			assertThat(AddUnrequestedRepairJobCommand.of(ORDER_ID, REPAIR_JOB_ID, null, EMPLOYEE_ID).quantity())
				.isEqualTo(1);
		}

		@Test
		void shouldRequireAPositiveQuantity() {
			assertThatThrownBy(() -> AddUnrequestedRepairJobCommand.of(ORDER_ID, REPAIR_JOB_ID, 0, EMPLOYEE_ID))
				.isInstanceOf(DomainException.class)
				.hasMessage("A quantidade do serviço na OS deve ser maior que zero.");
		}

		@Test
		void shouldRequireTheIds() {
			assertThatThrownBy(() -> AddUnrequestedRepairJobCommand.of(null, REPAIR_JOB_ID, 1, EMPLOYEE_ID))
				.isInstanceOf(DomainException.class)
				.hasMessage("O identificador da OS é obrigatório.");
			assertThatThrownBy(() -> AddUnrequestedRepairJobCommand.of(ORDER_ID, null, 1, EMPLOYEE_ID))
				.isInstanceOf(DomainException.class)
				.hasMessage("O serviço do catálogo é obrigatório.");
			assertThatThrownBy(() -> AddUnrequestedRepairJobCommand.of(ORDER_ID, REPAIR_JOB_ID, 1, null))
				.isInstanceOf(DomainException.class)
				.hasMessage("O funcionário que executa o comando é obrigatório.");
		}

	}

	@Nested
	class SearchServiceOrders {

		private final Pagination firstPage = new Pagination(0, 20);

		@Test
		void shouldKeepTheFiltersAndThePage() {
			UUID customerId = UUID.randomUUID();
			UUID vehicleId = UUID.randomUUID();

			SearchServiceOrdersCommand command = new SearchServiceOrdersCommand(Set.of(" RECEIVED ", "IN_DIAGNOSIS"),
					customerId, vehicleId, firstPage);

			assertThat(command.statuses()).containsExactlyInAnyOrder("RECEIVED", "IN_DIAGNOSIS");
			assertThat(command.customerId()).isEqualTo(customerId);
			assertThat(command.vehicleId()).isEqualTo(vehicleId);
			assertThat(command.pagination()).isEqualTo(firstPage);
		}

		@Test
		void shouldSearchEveryStatusWithoutAStatusFilter() {
			assertThat(new SearchServiceOrdersCommand(null, null, null, firstPage).statuses()).isEmpty();
			assertThat(new SearchServiceOrdersCommand(Set.of(), null, null, firstPage).statuses()).isEmpty();
		}

		@ParameterizedTest
		@ValueSource(strings = { "", "  " })
		void shouldDisregardABlankStatus(String status) {
			assertThat(new SearchServiceOrdersCommand(Set.of(status), null, null, firstPage).statuses()).isEmpty();
			assertThat(new SearchServiceOrdersCommand(Set.of(status, "RECEIVED"), null, null, firstPage).statuses())
				.containsExactly("RECEIVED");
		}

		@Test
		void shouldDisregardANullStatus() {
			Set<String> withNull = new HashSet<>();
			withNull.add(null);
			withNull.add("RECEIVED");

			assertThat(new SearchServiceOrdersCommand(withNull, null, null, firstPage).statuses())
				.containsExactly("RECEIVED");
		}

		@Test
		void shouldSearchEveryOrderWithoutAnyFilter() {
			SearchServiceOrdersCommand command = new SearchServiceOrdersCommand(null, null, null, firstPage);

			assertThat(command.statuses()).isEmpty();
			assertThat(command.customerId()).isNull();
			assertThat(command.vehicleId()).isNull();
			assertThat(command.pagination()).isEqualTo(firstPage);
		}

		@Test
		void shouldNotExposeTheStatusesForChange() {
			Set<String> statuses = new HashSet<>(Set.of("RECEIVED"));
			SearchServiceOrdersCommand command = new SearchServiceOrdersCommand(statuses, null, null, firstPage);
			statuses.add("DELIVERED");

			assertThat(command.statuses()).containsExactly("RECEIVED");
			assertThatThrownBy(() -> command.statuses().add("DELIVERED"))
				.isInstanceOf(UnsupportedOperationException.class);
		}

		@Test
		void shouldRequireThePage() {
			assertThatThrownBy(() -> new SearchServiceOrdersCommand(Set.of(), null, null, null))
				.isInstanceOf(DomainException.class)
				.hasMessage("A paginação é obrigatória.");
		}

	}

	@Nested
	class ViewServiceOrderDetails {

		@Test
		void shouldKeepTheOrder() {
			assertThat(new ViewServiceOrderDetailsCommand(ORDER_ID).serviceOrderId()).isEqualTo(ORDER_ID);
		}

		@Test
		void shouldRequireTheOrder() {
			assertThatThrownBy(() -> new ViewServiceOrderDetailsCommand(null)).isInstanceOf(DomainException.class)
				.hasMessage("O identificador da OS é obrigatório.");
		}

	}

	@Nested
	class CheckServiceOrderStatus {

		@Test
		void shouldKeepTheDocumentAndThePlate() {
			CheckServiceOrderStatusCommand command = new CheckServiceOrderStatusCommand(DOCUMENT, PLATE);

			assertThat(command.customerDocument()).isEqualTo(DOCUMENT);
			assertThat(command.licensePlate()).isEqualTo(PLATE);
		}

		@Test
		void shouldRequireTheCustomerDocument() {
			assertThatThrownBy(() -> new CheckServiceOrderStatusCommand(null, PLATE)).isInstanceOf(DomainException.class)
				.hasMessage("O documento do cliente é obrigatório.");
		}

		@Test
		void shouldRequireTheLicensePlate() {
			assertThatThrownBy(() -> new CheckServiceOrderStatusCommand(DOCUMENT, null))
				.isInstanceOf(DomainException.class)
				.hasMessage("A placa do veículo é obrigatória.");
		}

	}

	@Nested
	class CalculateAverageExecutionTime {

		@Test
		void shouldKeepThePeriod() {
			Period period = new Period(LocalDate.of(2026, 12, 1), null);

			assertThat(new CalculateAverageExecutionTimeCommand(period).period()).isEqualTo(period);
		}

		@Test
		void shouldRequireThePeriod() {
			assertThatThrownBy(() -> new CalculateAverageExecutionTimeCommand(null)).isInstanceOf(DomainException.class)
				.hasMessage("O período é obrigatório.");
		}

	}

}
