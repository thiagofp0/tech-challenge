package com.techchallenge.autorepair.core.services;

import com.techchallenge.autorepair.core.domain.entities.Customer;
import com.techchallenge.autorepair.core.domain.entities.ServiceOrder;
import com.techchallenge.autorepair.core.domain.entities.Vehicle;

/**
 * Ponte entre o core e o provedor de e-mail para o orçamento (ADR-0016, ADR-0026). A
 * {@code ServiceOrderApplication} decide quando o cliente é notificado (política "Quando
 * orçamento da OS é gerado, enviar notificação para o email do cliente solicitando
 * aprovação"); a implementação, em {@code infrastructure}, cuida do como: gera o token de
 * decisão de uso único, grava só o hash dele, monta o e-mail com o resumo do orçamento e os
 * links de aprovar e reprovar, e o entrega ao provedor.
 */
public interface QuoteNotificationService {

	/**
	 * Envia ao e-mail do cliente o orçamento da OS, que precisa estar gerado, pedindo a
	 * aprovação. Nunca lança exceção por falha do provedor ou do token: a falha é
	 * registrada pela implementação e a resposta é {@code false}, para que o fim do
	 * diagnóstico, já gravado, continue valendo.
	 *
	 * @return {@code true} se o provedor aceitou o e-mail
	 */
	boolean sendQuoteForApproval(Customer customer, Vehicle vehicle, ServiceOrder serviceOrder);

}
