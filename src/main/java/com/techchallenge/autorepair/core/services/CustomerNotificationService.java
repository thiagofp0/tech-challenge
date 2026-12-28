package com.techchallenge.autorepair.core.services;

import com.techchallenge.autorepair.core.domain.entities.Customer;
import com.techchallenge.autorepair.core.domain.entities.ServiceOrder;
import com.techchallenge.autorepair.core.domain.entities.Vehicle;

/**
 * Ponte entre o core e o provedor de e-mail para as notificações ao cliente (ADR-0016,
 * ADR-0026). O cliente recebe dois e-mails: o orçamento pedindo a aprovação e o aviso de
 * que a OS foi finalizada. A {@code CustomerNotificationApplication} decide quando cada um sai (as
 * políticas do Event Storming, que reagem aos eventos da OS; ADR-0031); a implementação, em
 * {@code infrastructure}, cuida do como:
 * monta o texto em português e o entrega ao provedor.
 * <p>
 * As notificações saem depois de a OS ser gravada. Nenhum método lança exceção por falha
 * do provedor: a falha é registrada pela implementação e a resposta é {@code false}, para
 * que a mudança de status, já gravada, continue valendo.
 */
public interface CustomerNotificationService {

	/**
	 * Política "Quando orçamento da OS é gerado, enviar notificação para o email do cliente
	 * solicitando aprovação": envia o orçamento da OS, que precisa estar gerado. Gera o
	 * token de decisão de uso único e grava só o hash dele, para os links de aprovar e
	 * reprovar do e-mail.
	 *
	 * @return {@code true} se o provedor aceitou o e-mail
	 */
	boolean sendQuoteForApproval(Customer customer, Vehicle vehicle, ServiceOrder serviceOrder);

	/**
	 * Política "Quando o serviço é Finalizado, o cliente é notificado por email": avisa que
	 * a OS, que precisa estar {@code FINISHED}, foi finalizada e que o veículo pode ser
	 * retirado. Vale para os dois caminhos até a finalização: o serviço executado e o
	 * orçamento reprovado, em que o e-mail diz que o serviço não foi executado.
	 *
	 * @return {@code true} se o provedor aceitou o e-mail
	 */
	boolean notifyServiceOrderFinished(Customer customer, Vehicle vehicle, ServiceOrder serviceOrder);

}
