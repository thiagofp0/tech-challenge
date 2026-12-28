package com.techchallenge.autorepair.core.application;

import static com.techchallenge.autorepair.core.domain.rules.InventoryReservationRules.releasePendingReservations;
import static com.techchallenge.autorepair.core.domain.rules.InventoryReservationRules.reservationsReleased;
import static com.techchallenge.autorepair.core.domain.rules.InventoryReservationRules.withoutReservation;
import static com.techchallenge.autorepair.core.domain.rules.ServiceOrderTransitionRules.nextState;
import static com.techchallenge.autorepair.core.domain.rules.ServiceOrderTransitionRules.statusChanges;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import com.techchallenge.autorepair.core.domain.base.events.DomainEvent;
import com.techchallenge.autorepair.core.domain.commands.serviceorder.DecideQuoteCommand;
import com.techchallenge.autorepair.core.domain.commands.serviceorder.ReviewQuoteCommand;
import com.techchallenge.autorepair.core.domain.entities.Customer;
import com.techchallenge.autorepair.core.domain.entities.InventoryItem;
import com.techchallenge.autorepair.core.domain.entities.Quote;
import com.techchallenge.autorepair.core.domain.entities.ServiceOrder;
import com.techchallenge.autorepair.core.domain.entities.ServiceOrderInventoryItem;
import com.techchallenge.autorepair.core.domain.entities.Vehicle;
import com.techchallenge.autorepair.core.domain.enums.QuoteStatus;
import com.techchallenge.autorepair.core.domain.enums.ServiceOrderStatus;
import com.techchallenge.autorepair.core.domain.events.QuoteApproved;
import com.techchallenge.autorepair.core.domain.events.QuoteRejected;
import com.techchallenge.autorepair.core.domain.exceptions.DomainException;
import com.techchallenge.autorepair.core.domain.exceptions.NotFoundException;
import com.techchallenge.autorepair.core.domain.results.QuoteReviewResult;
import com.techchallenge.autorepair.core.domain.valueobjects.Quantity;
import com.techchallenge.autorepair.core.services.CustomerService;
import com.techchallenge.autorepair.core.services.DomainEventService;
import com.techchallenge.autorepair.core.services.InventoryItemService;
import com.techchallenge.autorepair.core.services.ServiceOrderService;
import com.techchallenge.autorepair.core.services.TransactionService;
import com.techchallenge.autorepair.core.services.VehicleService;

/**
 * Casos de uso do orçamento da OS do ponto de vista do cliente (fluxos 1.6, 1.8 e 2 do Event
 * Storming, ADR-0032): a conferência do orçamento pelo link de decisão e a aprovação ou a
 * reprovação, que finaliza a OS (ADR-0027). O orçamento é gerado no fim do diagnóstico
 * ({@link DiagnosisApplication#finishDiagnosis}).
 * <p>
 * Recebe os comandos já válidos (ADR-0017) e confere as regras que dependem dos dados
 * gravados. O status da decisão é o único escolhido por uma Application, e não pela tabela
 * da máquina de estados, porque depende da decisão do cliente.
 */
public class QuoteApplication {

	static final String SERVICE_ORDER_CUSTOMER_NOT_FOUND_MESSAGE = "Cliente da OS não encontrado.";
	static final String SERVICE_ORDER_VEHICLE_NOT_FOUND_MESSAGE = "Veículo da OS não encontrado.";
	static final String INVALID_DECISION_LINK_MESSAGE = "Link de decisão inválido.";
	static final String QUOTE_ALREADY_APPROVED_MESSAGE = "O orçamento desta OS já foi aprovado.";
	static final String QUOTE_ALREADY_REJECTED_MESSAGE = "O orçamento desta OS já foi reprovado.";

	private final ServiceOrderService serviceOrderService;
	private final CustomerService customerService;
	private final VehicleService vehicleService;
	private final InventoryItemService inventoryItemService;
	private final TransactionService transactionService;
	private final DomainEventService domainEventService;
	private final Clock clock;

	public QuoteApplication(ServiceOrderService serviceOrderService, CustomerService customerService,
			VehicleService vehicleService, InventoryItemService inventoryItemService,
			TransactionService transactionService, DomainEventService domainEventService, Clock clock) {
		this.serviceOrderService = serviceOrderService;
		this.customerService = customerService;
		this.vehicleService = vehicleService;
		this.inventoryItemService = inventoryItemService;
		this.transactionService = transactionService;
		this.domainEventService = domainEventService;
		this.clock = clock;
	}

	/**
	 * Abertura do link de decisão do orçamento (ADR-0026): o resumo que o cliente confere
	 * antes de confirmar a decisão. Só lê; abrir o link não decide nada, para um leitor de
	 * e-mail que abre os links sozinho não aprovar nem reprovar o orçamento. Um orçamento
	 * já decidido também é mostrado, com a situação dele.
	 */
	public QuoteReviewResult reviewQuote(ReviewQuoteCommand command) {
		ServiceOrder order = findByDecisionToken(command.decisionToken());
		Customer customer = findCustomerOf(order);
		Vehicle vehicle = findVehicleOf(order);
		return new QuoteReviewResult(order, customer, vehicle);
	}

	/**
	 * "Avalia o orçamento da OS e responde o email com a decisão" (fluxos 1.6 e 2; ADR-0010):
	 * o cliente confirma, pelo link de decisão, a aprovação ou a reprovação. O orçamento
	 * precisa estar pendente: depois da decisão, o mesmo link só mostra o que foi decidido.
	 * Um orçamento pendente só existe numa OS {@code AWAITING_APPROVAL} (o construtor da OS
	 * garante), então a situação do orçamento basta.
	 * <ul>
	 * <li><b>"Orçamento aprovado":</b> o orçamento fica {@code APPROVED} com a data da
	 * decisão, e a OS continua aguardando, agora o mecânico iniciar a execução (fluxo 1.7).
	 * As peças/insumos continuam reservados.</li>
	 * <li><b>"Orçamento reprovado":</b> nada será executado, então a OS vai direto para
	 * {@code FINISHED} (ADR-0027) e todas as reservas dela são liberadas (ADR-0009): cada
	 * linha vira {@code RELEASED}, e a quantidade reservada de cada peça/insumo do estoque
	 * diminui, sem mudar a quantidade em mãos.</li>
	 * </ul>
	 * Na reprovação, a OS e as peças/insumos são agregados diferentes gravados na mesma
	 * transação (ADR-0024): uma reserva liberada na OS e presa no estoque, ou o contrário,
	 * deixaria o disponível errado. Se outra operação mudou a OS ou um item nesse
	 * meio-tempo (ex.: dois cliques no botão), o lock otimista recusa a gravação.
	 * <p>
	 * Depois da gravação, os eventos "Orçamento aprovado" ou "Orçamento reprovado" são
	 * publicados (ADR-0031); na reprovação, também a liberação de cada reserva e a mudança
	 * de status para {@code FINISHED}, à qual reage a política "Quando o serviço é
	 * Finalizado, o cliente é notificado por email" (fluxo 1.9; issue #101): o cliente fica
	 * sabendo que a OS foi finalizada sem a execução e que o veículo pode ser retirado. Como
	 * no orçamento (ADR-0026), o envio fica fora da transação e uma falha do provedor não
	 * desfaz a reprovação: fica só no log, sem aparecer para o cliente, que está na página
	 * da decisão.
	 */
	public ServiceOrder decideQuote(DecideQuoteCommand command) {
		ServiceOrder order = findByDecisionToken(command.decisionToken());
		Quote quote = order.getQuote().orElseThrow(() -> new NotFoundException(INVALID_DECISION_LINK_MESSAGE));
		if (quote.getStatus() == QuoteStatus.APPROVED) {
			throw new DomainException(QUOTE_ALREADY_APPROVED_MESSAGE);
		}
		if (quote.getStatus() == QuoteStatus.REJECTED) {
			throw new DomainException(QUOTE_ALREADY_REJECTED_MESSAGE);
		}
		Instant now = clock.instant();
		Quote decided = new Quote(quote.getServiceOrderId(), quote.getServicesTotal(), quote.getPartsTotal(),
				command.decision(), quote.getGeneratedAt(), now);
		if (command.decision() == QuoteStatus.APPROVED) {
			ServiceOrder approved = serviceOrderService.save(withQuote(order, ServiceOrderStatus.AWAITING_APPROVAL,
					order.getInventoryItems(), decided, now));
			domainEventService.publish(List.of(new QuoteApproved(order.getId(), now)));
			return approved;
		}
		List<InventoryItem> stockReleased = stockWithoutPendingReservations(order);
		ServiceOrder finished = withQuote(order, ServiceOrderStatus.FINISHED, releasePendingReservations(order, now),
				decided, now);
		ServiceOrder saved = saveWithStock(finished, stockReleased);
		List<DomainEvent> events = new ArrayList<>();
		events.add(new QuoteRejected(order.getId(), now));
		events.addAll(reservationsReleased(order, now));
		events.addAll(statusChanges(order, saved));
		domainEventService.publish(events);
		return saved;
	}

	/** A OS com o orçamento decidido; o resto do diagnóstico não muda e não há execução. */
	private static ServiceOrder withQuote(ServiceOrder order, ServiceOrderStatus status,
			List<ServiceOrderInventoryItem> inventoryItems, Quote quote, Instant decidedAt) {
		Instant finishedAt = status == ServiceOrderStatus.FINISHED ? decidedAt : null;
		// a decisão vem do cliente, pelo link do e-mail: a transição não tem funcionário (ADR-0027)
		return nextState(order, status, inventoryItems, quote, null, null, finishedAt, null, decidedAt, null);
	}

	/** A OS cujo orçamento foi enviado com este token; um token desconhecido é um link inválido. */
	private ServiceOrder findByDecisionToken(String decisionToken) {
		UUID serviceOrderId = serviceOrderService.findServiceOrderIdByQuoteDecisionToken(decisionToken)
			.orElseThrow(() -> new NotFoundException(INVALID_DECISION_LINK_MESSAGE));
		return findExisting(serviceOrderId);
	}

	private Customer findCustomerOf(ServiceOrder order) {
		return customerService.findCustomer(order.getCustomerId())
			.orElseThrow(() -> new NotFoundException(SERVICE_ORDER_CUSTOMER_NOT_FOUND_MESSAGE));
	}

	private Vehicle findVehicleOf(ServiceOrder order) {
		return vehicleService.findVehicle(order.getVehicleId())
			.orElseThrow(() -> new NotFoundException(SERVICE_ORDER_VEHICLE_NOT_FOUND_MESSAGE));
	}

	/** As peças/insumos do estoque sem as reservas pendentes desta OS; a quantidade em mãos não muda. */
	private List<InventoryItem> stockWithoutPendingReservations(ServiceOrder order) {
		return order.getInventoryItems()
			.stream()
			.filter(ServiceOrderInventoryItem::isReserved)
			.map(line -> withoutReservation(findStockOf(line), line, Quantity.zero()))
			.toList();
	}

	private InventoryItem findStockOf(ServiceOrderInventoryItem line) {
		return inventoryItemService.findInventoryItem(line.getInventoryItemId())
			.orElseThrow(() -> new NotFoundException(InventoryItemApplication.NOT_FOUND_MESSAGE));
	}

	/**
	 * Grava as peças/insumos do estoque e a OS na mesma transação (ADR-0024): uma reserva
	 * resolvida na OS e presa no estoque, ou o contrário, deixaria o estoque errado.
	 */
	private ServiceOrder saveWithStock(ServiceOrder order, List<InventoryItem> stock) {
		return transactionService.inTransaction(() -> {
			stock.forEach(inventoryItemService::save);
			return serviceOrderService.save(order);
		});
	}

	private ServiceOrder findExisting(UUID serviceOrderId) {
		return serviceOrderService.findServiceOrder(serviceOrderId)
			.orElseThrow(() -> new NotFoundException(ServiceOrderApplication.SERVICE_ORDER_NOT_FOUND_MESSAGE));
	}

}
