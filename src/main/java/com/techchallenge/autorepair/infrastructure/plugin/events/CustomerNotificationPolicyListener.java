package com.techchallenge.autorepair.infrastructure.plugin.events;

import com.techchallenge.autorepair.core.application.CustomerNotificationPolicy;
import com.techchallenge.autorepair.core.domain.events.QuoteGenerated;
import com.techchallenge.autorepair.core.domain.events.ServiceOrderStatusChanged;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/**
 * Liga os eventos da OS às políticas de notificação do cliente do core (ADR-0031): o
 * orçamento gerado e a OS finalizada. Uma política não cumprida fica marcada no envelope,
 * para o comando informar se o e-mail saiu.
 */
@Slf4j
@Component
public class CustomerNotificationPolicyListener {

	private final CustomerNotificationPolicy customerNotificationPolicy;

	public CustomerNotificationPolicyListener(CustomerNotificationPolicy customerNotificationPolicy) {
		this.customerNotificationPolicy = customerNotificationPolicy;
	}

	@EventListener
	public void onQuoteGenerated(PublishedDomainEvent<QuoteGenerated> published) {
		if (!customerNotificationPolicy.onQuoteGenerated(published.getEvent())) {
			notFulfilled(published, "o envio do orçamento");
		}
	}

	@EventListener
	public void onServiceOrderStatusChanged(PublishedDomainEvent<ServiceOrderStatusChanged> published) {
		if (!customerNotificationPolicy.onServiceOrderStatusChanged(published.getEvent())) {
			notFulfilled(published, "o aviso de OS finalizada");
		}
	}

	private static void notFulfilled(PublishedDomainEvent<?> published, String policy) {
		log.warn("Não foi cumprida a política com {} da OS {}.", policy, published.getEvent().aggregateId());
		published.policyNotFulfilled();
	}

}
