package com.techchallenge.autorepair.infrastructure.mappers;

import static com.techchallenge.autorepair.infrastructure.mappers.BrazilianFormat.money;
import static com.techchallenge.autorepair.infrastructure.mappers.BrazilianFormat.quantity;

import java.util.Arrays;
import java.util.List;

import com.techchallenge.autorepair.core.domain.commands.serviceorder.DecideQuoteCommand;
import com.techchallenge.autorepair.core.domain.commands.serviceorder.ReviewQuoteCommand;
import com.techchallenge.autorepair.core.domain.entities.Quote;
import com.techchallenge.autorepair.core.domain.entities.ServiceOrder;
import com.techchallenge.autorepair.core.domain.entities.ServiceOrderInventoryItem;
import com.techchallenge.autorepair.core.domain.entities.ServiceOrderRepairJob;
import com.techchallenge.autorepair.core.domain.entities.Vehicle;
import com.techchallenge.autorepair.core.domain.enums.QuoteStatus;
import com.techchallenge.autorepair.core.domain.results.QuoteReviewResult;
import com.techchallenge.autorepair.infrastructure.dto.api.responsemodel.QuoteReviewResponseModel.Line;
import com.techchallenge.autorepair.infrastructure.dto.api.responsemodel.QuoteReviewResponseModel;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;

/**
 * Conversões da página de decisão do orçamento: o token e a decisão recebidos no link ou
 * no formulário viram comandos, e o {@link QuoteReviewResult} vira o modelo da página. Sem regra
 * de negócio: os comandos validam o que receberam.
 */
@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class QuoteDecisionMapper {

	public static ReviewQuoteCommand toReviewCommand(String decisionToken) {
		return new ReviewQuoteCommand(decisionToken);
	}

	/** A decisão chega como texto do formulário; um valor desconhecido vira ausente, e o comando o recusa. */
	public static DecideQuoteCommand toDecideCommand(String decisionToken, String decision) {
		return new DecideQuoteCommand(decisionToken, toQuoteStatus(decision));
	}

	/** A decisão do link aberto, se for aprovar ou reprovar; senão a página oferece as duas. */
	public static QuoteStatus toRequestedDecision(String decision) {
		QuoteStatus status = toQuoteStatus(decision);
		return status == QuoteStatus.PENDING ? null : status;
	}

	public static QuoteReviewResponseModel toResponse(QuoteReviewResult review, QuoteStatus requestedDecision) {
		ServiceOrder order = review.serviceOrder();
		Quote quote = order.getQuote().orElseThrow();
		Vehicle vehicle = review.vehicle();
		return new QuoteReviewResponseModel(review.customer().getName(), vehicle.getBrand() + " " + vehicle.getModel(),
				vehicle.getLicensePlate().value(), order.getId().toString(), toLines(order.getRequestedRepairJobs()),
				toLines(order.getUnrequestedRepairJobs()), toInventoryLines(order.getInventoryItems()),
				money(quote.getServicesTotal()), money(quote.getPartsTotal()), money(quote.getTotalAmount()),
				quote.getStatus(), quote.getDecidedAt() == null ? null : BrazilianFormat.dateTime(quote.getDecidedAt()),
				requestedDecision);
	}

	private static List<Line> toLines(List<ServiceOrderRepairJob> repairJobs) {
		return repairJobs.stream()
			.map(job -> new Line(job.getName(), String.valueOf(job.getQuantity()), money(job.getUnitPrice()),
					money(job.getTotalPrice())))
			.toList();
	}

	private static List<Line> toInventoryLines(List<ServiceOrderInventoryItem> items) {
		return items.stream()
			.map(item -> new Line(item.getName(), quantity(item.getReservedQuantity()), money(item.getUnitPrice()),
					money(item.getReservedTotalPrice())))
			.toList();
	}

	private static QuoteStatus toQuoteStatus(String decision) {
		return Arrays.stream(QuoteStatus.values())
			.filter(status -> status.name().equals(decision))
			.findFirst()
			.orElse(null);
	}

}
