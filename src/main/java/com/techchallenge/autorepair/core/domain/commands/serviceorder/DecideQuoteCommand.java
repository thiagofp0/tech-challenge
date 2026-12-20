package com.techchallenge.autorepair.core.domain.commands.serviceorder;

import com.techchallenge.autorepair.core.domain.enums.QuoteStatus;
import com.techchallenge.autorepair.core.domain.exceptions.DomainException;

/**
 * Comando "Avalia o orçamento da OS e responde o email com a decisão" (fluxos 1.6 e 2 do
 * Event Storming; ADR-0010, ADR-0017): o cliente aprova ou reprova o orçamento pelo link
 * de decisão do e-mail, identificado pelo token de decisão.
 * <p>
 * Valida só o que está no pedido (ADR-0019): o token tem o formato gerado no e-mail, e a
 * decisão é aprovar ou reprovar ({@code PENDING} não é uma decisão). O orçamento ainda
 * estar pendente depende dos dados gravados e fica na {@code ServiceOrderApplication}.
 */
public record DecideQuoteCommand(String decisionToken, QuoteStatus decision) {

	static final String DECISION_REQUIRED_MESSAGE = "Informe se o orçamento é aprovado ou reprovado.";

	public DecideQuoteCommand {
		ServiceOrderCommandRules.requireDecisionToken(decisionToken);
		if (decision == null || decision == QuoteStatus.PENDING) {
			throw new DomainException(DECISION_REQUIRED_MESSAGE);
		}
	}

}
