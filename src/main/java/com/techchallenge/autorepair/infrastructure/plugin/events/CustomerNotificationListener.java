package com.techchallenge.autorepair.infrastructure.plugin.events;

import com.techchallenge.autorepair.core.application.CustomerNotificationApplication;
import com.techchallenge.autorepair.core.domain.events.QuoteGenerated;
import com.techchallenge.autorepair.core.domain.events.ServiceOrderStatusChanged;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/**
 * Liga os eventos da OS aos casos de uso de notificação do cliente (ADR-0031,
 * {@link CustomerNotificationApplication}): o orçamento gerado e a OS finalizada. Uma
 * política não cumprida fica marcada no envelope, para o comando informar se o e-mail saiu.
 */
@Slf4j
@Component
public class CustomerNotificationListener {

	private final CustomerNotificationApplication customerNotificationApplication;

	public CustomerNotificationListener(CustomerNotificationApplication customerNotificationApplication) {
		this.customerNotificationApplication = customerNotificationApplication;
	}

	@EventListener
	public void onQuoteGenerated(PublishedDomainEvent<QuoteGenerated> published) {
		if (!customerNotificationApplication.sendQuoteForApproval(published.getEvent())) {
			notFulfilled(published, "o envio do orçamento");
		}
	}

	@EventListener
	public void onServiceOrderStatusChanged(PublishedDomainEvent<ServiceOrderStatusChanged> published) {
		if (!customerNotificationApplication.notifyServiceOrderFinished(published.getEvent())) {
			notFulfilled(published, "o aviso de OS finalizada");
		}
	}

	private static void notFulfilled(PublishedDomainEvent<?> published, String policy) {
		log.warn("Não foi cumprida a política com {} da OS {}.", policy, published.getEvent().aggregateId());
		published.policyNotFulfilled();
	}

}
