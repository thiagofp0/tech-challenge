package com.techchallenge.autorepair.infrastructure.plugin.events;

import lombok.extern.slf4j.Slf4j;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/**
 * Registra no log cada evento de domínio publicado (ADR-0031). Os eventos só levam ids,
 * status, quantidades e valores: nenhum dado pessoal do cliente vai para o log.
 */
@Slf4j
@Component
public class DomainEventLogListener {

	@EventListener
	public void log(PublishedDomainEvent<?> published) {
		log.info("Evento de domínio: {}", published.getEvent());
	}

}
