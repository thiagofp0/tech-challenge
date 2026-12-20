package com.techchallenge.autorepair.core.domain.commands.serviceorder;

/**
 * Abertura do link de decisão do orçamento (ADR-0026): o cliente vê o resumo do orçamento
 * e é convidado a confirmar a decisão. Não muda nada; a decisão é o
 * {@link DecideQuoteCommand}.
 * <p>
 * Valida só o que está no pedido (ADR-0019): o token de decisão tem o formato gerado no
 * e-mail. Se ele corresponde a algum orçamento depende dos dados gravados e fica na
 * {@code ServiceOrderApplication}.
 */
public record ReviewQuoteCommand(String decisionToken) {

	public ReviewQuoteCommand {
		ServiceOrderCommandRules.requireDecisionToken(decisionToken);
	}

}
