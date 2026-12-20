package com.techchallenge.autorepair.infrastructure.dto.api.responsemodel;

import java.util.List;

import com.techchallenge.autorepair.core.domain.enums.QuoteStatus;

/**
 * O orçamento como o cliente o vê na página de decisão (ADR-0026, ADR-0027): textos já no
 * formato brasileiro, prontos para o template. Os valores crus continuam na API JSON da OS.
 *
 * @param requestedDecision a decisão do link aberto ({@code APPROVED} ou {@code REJECTED}),
 * ou {@code null} se o link não trouxe uma válida; só destaca o botão correspondente
 * @param decidedAt data da decisão, ou {@code null} enquanto o orçamento está pendente
 */
public record QuoteReviewResponseModel(String customerName, String vehicle, String licensePlate,
		String serviceOrderId, List<Line> requestedRepairJobs, List<Line> unrequestedRepairJobs,
		List<Line> inventoryItems, String servicesTotal, String partsTotal, String totalAmount, QuoteStatus status,
		String decidedAt, QuoteStatus requestedDecision) {

	/** Uma linha do orçamento: "Troca de óleo: 1 × R$ 120,00 = R$ 120,00". */
	public record Line(String name, String quantity, String unitPrice, String total) {
	}

	public boolean isPending() {
		return status == QuoteStatus.PENDING;
	}

	public boolean isApproved() {
		return status == QuoteStatus.APPROVED;
	}

}
