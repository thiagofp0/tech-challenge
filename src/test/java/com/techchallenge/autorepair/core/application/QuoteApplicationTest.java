package com.techchallenge.autorepair.core.application;

import static com.techchallenge.autorepair.core.application.ServiceOrderCommandAssertions.assertTransitionAdded;
import static com.techchallenge.autorepair.core.application.ServiceOrderCommandAssertions.publishedEvents;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;
import java.util.stream.Stream;

import com.techchallenge.autorepair.core.domain.commands.serviceorder.DecideQuoteCommand;
import com.techchallenge.autorepair.core.domain.commands.serviceorder.ReviewQuoteCommand;
import com.techchallenge.autorepair.core.domain.entities.Customer;
import com.techchallenge.autorepair.core.domain.entities.InventoryItem;
import com.techchallenge.autorepair.core.domain.entities.ServiceOrder;
import com.techchallenge.autorepair.core.domain.entities.ServiceOrderInventoryItem;
import com.techchallenge.autorepair.core.domain.entities.ServiceOrderTestBuilder;
import com.techchallenge.autorepair.core.domain.entities.Vehicle;
import com.techchallenge.autorepair.core.domain.enums.DocumentType;
import com.techchallenge.autorepair.core.domain.enums.InventoryItemType;
import com.techchallenge.autorepair.core.domain.enums.InventoryItemUsageStatus;
import com.techchallenge.autorepair.core.domain.enums.QuoteStatus;
import com.techchallenge.autorepair.core.domain.enums.ServiceOrderStatus;
import com.techchallenge.autorepair.core.domain.enums.UnitOfMeasure;
import com.techchallenge.autorepair.core.domain.events.InventoryItemReservationReleased;
import com.techchallenge.autorepair.core.domain.events.QuoteApproved;
import com.techchallenge.autorepair.core.domain.events.QuoteRejected;
import com.techchallenge.autorepair.core.domain.events.ServiceOrderStatusChanged;
import com.techchallenge.autorepair.core.domain.exceptions.DomainException;
import com.techchallenge.autorepair.core.domain.exceptions.NotFoundException;
import com.techchallenge.autorepair.core.domain.results.QuoteReviewResult;
import com.techchallenge.autorepair.core.domain.valueobjects.CustomerDocument;
import com.techchallenge.autorepair.core.domain.valueobjects.Email;
import com.techchallenge.autorepair.core.domain.valueobjects.LicensePlate;
import com.techchallenge.autorepair.core.domain.valueobjects.ModelYear;
import com.techchallenge.autorepair.core.domain.valueobjects.PhoneNumber;
import com.techchallenge.autorepair.core.domain.valueobjects.Quantity;
import com.techchallenge.autorepair.core.services.CustomerService;
import com.techchallenge.autorepair.core.services.DomainEventService;
import com.techchallenge.autorepair.core.services.InventoryItemService;
import com.techchallenge.autorepair.core.services.ServiceOrderService;
import com.techchallenge.autorepair.core.services.TransactionService;
import com.techchallenge.autorepair.core.services.VehicleService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class QuoteApplicationTest {

	private static final Instant NOW = Instant.parse("2026-12-19T13:00:00Z");
	private static final UUID CUSTOMER_ID = UUID.randomUUID();
	private static final UUID VEHICLE_ID = UUID.randomUUID();
	private static final CustomerDocument DOCUMENT = CustomerDocument.of(DocumentType.CPF, "52998224725");
	private static final LicensePlate PLATE = LicensePlate.of("ABC1D23");

	@Mock
	private ServiceOrderService serviceOrderService;

	@Mock
	private CustomerService customerService;

	@Mock
	private VehicleService vehicleService;

	@Mock
	private InventoryItemService inventoryItemService;

	@Mock
	private TransactionService transactionService;

	@Mock
	private DomainEventService domainEventService;

	private QuoteApplication application;

	@BeforeEach
	void setUp() {
		application = new QuoteApplication(serviceOrderService, customerService, vehicleService, inventoryItemService,
				transactionService, domainEventService, Clock.fixed(NOW, ZoneOffset.UTC));
	}

	/** Um token no formato gerado no e-mail: 43 caracteres base64url. */
	private static final String DECISION_TOKEN = "Ab1-_Ab1-_Ab1-_Ab1-_Ab1-_Ab1-_Ab1-_Ab1-_Ab1";

	/** O token do e-mail aponta para a OS. */
	private void givenTheDecisionTokenOf(ServiceOrder order) {
		when(serviceOrderService.findServiceOrderIdByQuoteDecisionToken(DECISION_TOKEN))
			.thenReturn(Optional.of(order.getId()));
		when(serviceOrderService.findServiceOrder(order.getId())).thenReturn(Optional.of(order));
	}

	private static ServiceOrder awaitingApproval(QuoteStatus quoteStatus) {
		return ServiceOrderTestBuilder.inStatus(ServiceOrderStatus.AWAITING_APPROVAL)
			.customerId(CUSTOMER_ID)
			.vehicleId(VEHICLE_ID)
			.quoteStatus(quoteStatus)
			.version(4L)
			.build();
	}

	@Nested
	class ReviewQuote {

		@Test
		void shouldShowTheOrderTheCustomerAndTheVehicleOfTheDecisionLink() {
			ServiceOrder order = awaitingApproval(QuoteStatus.PENDING);
			givenTheDecisionTokenOf(order);
			Customer customer = new Customer(CUSTOMER_ID, "Maria Silva", DOCUMENT, Email.of("maria@exemplo.com"),
					PhoneNumber.of("11987654321"), 0L);
			Vehicle vehicle = new Vehicle(VEHICLE_ID, CUSTOMER_ID, PLATE, "Fiat", "Argo", ModelYear.of(2022), 0L);
			when(customerService.findCustomer(CUSTOMER_ID)).thenReturn(Optional.of(customer));
			when(vehicleService.findVehicle(VEHICLE_ID)).thenReturn(Optional.of(vehicle));

			QuoteReviewResult review = application.reviewQuote(new ReviewQuoteCommand(DECISION_TOKEN));

			assertThat(review.serviceOrder()).isSameAs(order);
			assertThat(review.customer()).isSameAs(customer);
			assertThat(review.vehicle()).isSameAs(vehicle);
			verify(serviceOrderService, never()).save(any());
			verifyNoInteractions(transactionService, inventoryItemService);
		}

		@Test
		void shouldNotShowAQuoteForAnUnknownDecisionToken() {
			when(serviceOrderService.findServiceOrderIdByQuoteDecisionToken(DECISION_TOKEN)).thenReturn(Optional.empty());

			assertThatThrownBy(() -> application.reviewQuote(new ReviewQuoteCommand(DECISION_TOKEN)))
				.isInstanceOf(NotFoundException.class)
				.hasMessage("Link de decisão inválido.");
		}

		@Test
		void shouldNotShowTheQuoteWhenTheCustomerOfTheOrderIsMissing() {
			givenTheDecisionTokenOf(awaitingApproval(QuoteStatus.PENDING));
			when(customerService.findCustomer(CUSTOMER_ID)).thenReturn(Optional.empty());

			assertThatThrownBy(() -> application.reviewQuote(new ReviewQuoteCommand(DECISION_TOKEN)))
				.isInstanceOf(NotFoundException.class)
				.hasMessage("Cliente da OS não encontrado.");
		}

		@Test
		void shouldNotShowTheQuoteWhenTheVehicleOfTheOrderIsMissing() {
			givenTheDecisionTokenOf(awaitingApproval(QuoteStatus.PENDING));
			when(customerService.findCustomer(CUSTOMER_ID)).thenReturn(Optional.of(new Customer(CUSTOMER_ID,
					"Maria Silva", DOCUMENT, Email.of("maria@exemplo.com"), PhoneNumber.of("11987654321"), 0L)));
			when(vehicleService.findVehicle(VEHICLE_ID)).thenReturn(Optional.empty());

			assertThatThrownBy(() -> application.reviewQuote(new ReviewQuoteCommand(DECISION_TOKEN)))
				.isInstanceOf(NotFoundException.class)
				.hasMessage("Veículo da OS não encontrado.");
		}

	}

	@Nested
	class DecideQuote {

		/** A peça/insumo do estoque reservada pela linha da OS: 10 em mãos, 6 reservados (4,5 desta OS). */
		private InventoryItem stockOf(ServiceOrderInventoryItem line) {
			return new InventoryItem(line.getInventoryItemId(), line.getName(), null, InventoryItemType.SUPPLY,
					UnitOfMeasure.LITER, line.getUnitPrice(), Quantity.of(10), Quantity.of(6), 3L);
		}

		/** A transação roda o trabalho e as gravações devolvem o que receberam. */
		private void givenTheSavesSucceed() {
			lenient().when(transactionService.inTransaction(any()))
				.thenAnswer(invocation -> invocation.<Supplier<?>>getArgument(0).get());
			when(serviceOrderService.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
			lenient().when(inventoryItemService.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
		}

		@Test
		void shouldRecordTheApprovalAndKeepTheOrderAwaitingTheExecution() {
			ServiceOrder pending = awaitingApproval(QuoteStatus.PENDING);
			givenTheDecisionTokenOf(pending);
			givenTheSavesSucceed();

			ServiceOrder order = application.decideQuote(new DecideQuoteCommand(DECISION_TOKEN, QuoteStatus.APPROVED));

			assertThat(order.getStatus()).isEqualTo(ServiceOrderStatus.AWAITING_APPROVAL);
			assertThat(order.getQuote()).hasValueSatisfying(quote -> {
				assertThat(quote.getStatus()).isEqualTo(QuoteStatus.APPROVED);
				assertThat(quote.getDecidedAt()).isEqualTo(NOW);
				assertThat(quote.getTotalAmount()).isEqualTo(pending.getQuote().orElseThrow().getTotalAmount());
				assertThat(quote.getGeneratedAt()).isEqualTo(pending.getQuote().orElseThrow().getGeneratedAt());
			});
			assertThat(order.getInventoryItems()).isEqualTo(pending.getInventoryItems())
				.allMatch(ServiceOrderInventoryItem::isReserved);
			assertThat(order.getFinishedAt()).isNull();
			assertThat(order.getStatusHistory()).as("a aprovação não muda o status")
				.isEqualTo(pending.getStatusHistory());
			assertThat(order.getVersion()).isEqualTo(4L);
			verify(serviceOrderService).save(order);
			verifyNoInteractions(transactionService, inventoryItemService);
			// A OS aprovada ainda vai ser executada: só a aprovação, sem mudança de status
			assertThat(publishedEvents(domainEventService)).containsExactly(new QuoteApproved(order.getId(), NOW));
		}

		@Test
		void shouldFinishTheOrderAndReleaseEveryReservationWhenTheQuoteIsRejected() {
			ServiceOrder pending = awaitingApproval(QuoteStatus.PENDING);
			ServiceOrderInventoryItem line = pending.getInventoryItems().getFirst();
			InventoryItem stock = stockOf(line);
			givenTheDecisionTokenOf(pending);
			when(inventoryItemService.findInventoryItem(stock.getId())).thenReturn(Optional.of(stock));
			givenTheSavesSucceed();

			ServiceOrder order = application.decideQuote(new DecideQuoteCommand(DECISION_TOKEN, QuoteStatus.REJECTED));

			assertThat(order.getStatus()).isEqualTo(ServiceOrderStatus.FINISHED);
			assertThat(order.getFinishedAt()).isEqualTo(NOW);
			assertThat(order.getExecutionStartedAt()).isNull();
			// A reprovação é do cliente, pelo link do e-mail: a transição não tem funcionário
			assertTransitionAdded(pending, order, ServiceOrderStatus.FINISHED, NOW, null);
			assertThat(order.getQuote()).hasValueSatisfying(quote -> {
				assertThat(quote.getStatus()).isEqualTo(QuoteStatus.REJECTED);
				assertThat(quote.getDecidedAt()).isEqualTo(NOW);
			});
			assertThat(order.getInventoryItems()).singleElement().satisfies(released -> {
				assertThat(released.getId()).isEqualTo(line.getId());
				assertThat(released.getUsageStatus()).isEqualTo(InventoryItemUsageStatus.RELEASED);
				assertThat(released.getReservedQuantity()).isEqualTo(line.getReservedQuantity());
				assertThat(released.getUsedQuantity()).isNull();
				assertThat(released.getResolvedAt()).isEqualTo(NOW);
			});
			ArgumentCaptor<InventoryItem> savedStock = ArgumentCaptor.forClass(InventoryItem.class);
			InOrder inOrder = inOrder(transactionService, inventoryItemService, serviceOrderService);
			inOrder.verify(transactionService).inTransaction(any());
			inOrder.verify(inventoryItemService).save(savedStock.capture());
			inOrder.verify(serviceOrderService).save(order);
			// 6 reservados − 4,5 desta OS; os 10 em mãos não mudam
			assertThat(savedStock.getValue().getReservedQuantity()).isEqualTo(Quantity.of(new BigDecimal("1.5")));
			assertThat(savedStock.getValue().getOnHandQuantity()).isEqualTo(Quantity.of(10));
			assertThat(savedStock.getValue().getVersion()).isEqualTo(3L);
		}

		@Test
		void shouldSaveTheStockAlwaysInTheSameOrderWhenTheQuoteIsRejected() {
			List<ServiceOrderInventoryItem> lines = Stream
				.of(ServiceOrderTestBuilder.reservedItem("Óleo", "40", "2"),
						ServiceOrderTestBuilder.reservedItem("Filtro", "30", "1"))
				.sorted(Comparator.comparing(ServiceOrderInventoryItem::getInventoryItemId).reversed())
				.toList();
			givenTheDecisionTokenOf(ServiceOrderTestBuilder.inStatus(ServiceOrderStatus.AWAITING_APPROVAL)
				.inventoryItems(lines)
				.build());
			lines.forEach(line -> when(inventoryItemService.findInventoryItem(line.getInventoryItemId()))
				.thenReturn(Optional.of(stockOf(line))));
			givenTheSavesSucceed();

			application.decideQuote(new DecideQuoteCommand(DECISION_TOKEN, QuoteStatus.REJECTED));

			ArgumentCaptor<InventoryItem> savedStock = ArgumentCaptor.forClass(InventoryItem.class);
			verify(inventoryItemService, times(2)).save(savedStock.capture());
			// Pelo id, o inverso da ordem das linhas: assim duas OS não travam uma à outra (ADR-0024)
			assertThat(savedStock.getAllValues()).extracting(InventoryItem::getId)
				.containsExactly(lines.get(1).getInventoryItemId(), lines.get(0).getInventoryItemId());
		}

		@Test
		void shouldFinishARejectedOrderWithoutPartsWithoutTouchingTheStock() {
			ServiceOrder pending = ServiceOrderTestBuilder.inStatus(ServiceOrderStatus.AWAITING_APPROVAL)
				.customerId(CUSTOMER_ID)
				.vehicleId(VEHICLE_ID)
				.inventoryItems(List.of())
				.build();
			givenTheDecisionTokenOf(pending);
			givenTheSavesSucceed();

			ServiceOrder order = application.decideQuote(new DecideQuoteCommand(DECISION_TOKEN, QuoteStatus.REJECTED));

			assertThat(order.getStatus()).isEqualTo(ServiceOrderStatus.FINISHED);
			verify(inventoryItemService, never()).save(any());
		}

		@Test
		void shouldPublishTheRejectionTheReleasesAndTheFinishingOnlyAfterTheRejectionIsSaved() {
			ServiceOrder pending = awaitingApproval(QuoteStatus.PENDING);
			ServiceOrderInventoryItem line = pending.getInventoryItems().getFirst();
			givenTheDecisionTokenOf(pending);
			when(inventoryItemService.findInventoryItem(line.getInventoryItemId()))
				.thenReturn(Optional.of(stockOf(line)));
			givenTheSavesSucceed();

			ServiceOrder order = application.decideQuote(new DecideQuoteCommand(DECISION_TOKEN, QuoteStatus.REJECTED));

			InOrder inOrder = inOrder(transactionService, serviceOrderService, domainEventService);
			inOrder.verify(transactionService).inTransaction(any());
			inOrder.verify(serviceOrderService).save(order);
			inOrder.verify(domainEventService).publish(any());
			// A reprovação é do cliente: a mudança para Finalizada não tem funcionário
			assertThat(publishedEvents(domainEventService)).containsExactly(new QuoteRejected(order.getId(), NOW),
					new InventoryItemReservationReleased(order.getId(), line.getInventoryItemId(),
							line.getReservedQuantity(), NOW),
					new ServiceOrderStatusChanged(order.getId(), ServiceOrderStatus.AWAITING_APPROVAL,
							ServiceOrderStatus.FINISHED, null, NOW));
		}

		@Test
		void shouldKeepTheOrderFinishedWhenTheCustomerCannotBeNotified() {
			ServiceOrder pending = ServiceOrderTestBuilder.inStatus(ServiceOrderStatus.AWAITING_APPROVAL)
				.customerId(CUSTOMER_ID)
				.vehicleId(VEHICLE_ID)
				.inventoryItems(List.of())
				.build();
			givenTheDecisionTokenOf(pending);
			givenTheSavesSucceed();
			when(domainEventService.publish(any())).thenReturn(false);

			ServiceOrder order = application.decideQuote(new DecideQuoteCommand(DECISION_TOKEN, QuoteStatus.REJECTED));

			assertThat(order.getStatus()).isEqualTo(ServiceOrderStatus.FINISHED);
			assertThat(order.getQuote().orElseThrow().getStatus()).isEqualTo(QuoteStatus.REJECTED);
		}

		@Test
		void shouldNotDecideWithAnUnknownDecisionToken() {
			when(serviceOrderService.findServiceOrderIdByQuoteDecisionToken(DECISION_TOKEN)).thenReturn(Optional.empty());

			assertThatThrownBy(
					() -> application.decideQuote(new DecideQuoteCommand(DECISION_TOKEN, QuoteStatus.APPROVED)))
				.isInstanceOf(NotFoundException.class)
				.hasMessage("Link de decisão inválido.");
			verify(serviceOrderService, never()).save(any());
		}

		@ParameterizedTest
		@CsvSource({ "APPROVED, APPROVED, O orçamento desta OS já foi aprovado.",
				"APPROVED, REJECTED, O orçamento desta OS já foi aprovado.",
				"REJECTED, APPROVED, O orçamento desta OS já foi reprovado.",
				"REJECTED, REJECTED, O orçamento desta OS já foi reprovado." })
		void shouldNotDecideAQuoteThatWasAlreadyDecided(QuoteStatus previous, QuoteStatus decision, String message) {
			ServiceOrder decided = previous == QuoteStatus.APPROVED ? awaitingApproval(QuoteStatus.APPROVED)
					: ServiceOrderTestBuilder.inStatus(ServiceOrderStatus.FINISHED, QuoteStatus.REJECTED).build();
			givenTheDecisionTokenOf(decided);

			assertThatThrownBy(() -> application.decideQuote(new DecideQuoteCommand(DECISION_TOKEN, decision)))
				.isInstanceOf(DomainException.class)
				.hasMessage(message);
			verify(serviceOrderService, never()).save(any());
			verifyNoInteractions(transactionService, inventoryItemService, domainEventService);
		}

		@Test
		void shouldNotDecideWhenTheOrderHasNoQuote() {
			givenTheDecisionTokenOf(ServiceOrderTestBuilder.inStatus(ServiceOrderStatus.IN_DIAGNOSIS).build());

			assertThatThrownBy(
					() -> application.decideQuote(new DecideQuoteCommand(DECISION_TOKEN, QuoteStatus.APPROVED)))
				.isInstanceOf(NotFoundException.class)
				.hasMessage("Link de decisão inválido.");
		}

		@Test
		void shouldNotRejectWhenAReservedPartIsMissingFromTheStock() {
			ServiceOrder pending = awaitingApproval(QuoteStatus.PENDING);
			givenTheDecisionTokenOf(pending);
			when(inventoryItemService.findInventoryItem(any())).thenReturn(Optional.empty());

			assertThatThrownBy(
					() -> application.decideQuote(new DecideQuoteCommand(DECISION_TOKEN, QuoteStatus.REJECTED)))
				.isInstanceOf(NotFoundException.class)
				.hasMessage("Peça/insumo não encontrada.");
			verifyNoInteractions(transactionService);
			verify(serviceOrderService, never()).save(any());
		}

	}

}
