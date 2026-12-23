package com.techchallenge.autorepair.infrastructure.plugin.events;

import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

import com.techchallenge.autorepair.core.domain.base.events.DomainEvent;
import com.techchallenge.autorepair.core.services.DomainEventService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

/**
 * Publica os eventos de domínio com o {@link ApplicationEventPublisher} do Spring
 * (ADR-0031), em memória e de forma síncrona: cada evento vai, na ordem do comando,
 * dentro de um {@link PublishedDomainEvent} para os listeners de
 * {@code infrastructure/plugin/events}. Quando um listener lança uma exceção, ela é
 * registrada no log e a publicação segue para os outros eventos: o comando já foi
 * gravado e não pode ser desfeito por uma reação a ele.
 */
@Slf4j
@Component
public class DomainEventServiceImpl implements DomainEventService {

	private final ApplicationEventPublisher applicationEventPublisher;

	public DomainEventServiceImpl(ApplicationEventPublisher applicationEventPublisher) {
		this.applicationEventPublisher = applicationEventPublisher;
	}

	@Override
	public boolean publish(List<DomainEvent> events) {
		AtomicBoolean fulfilled = new AtomicBoolean(true);
		for (DomainEvent event : events) {
			PublishedDomainEvent<DomainEvent> published = new PublishedDomainEvent<>(event, fulfilled);
			try {
				applicationEventPublisher.publishEvent(published);
			}
			catch (RuntimeException e) {
				log.error("Falha ao reagir ao evento {} da OS {}.", event.getClass().getSimpleName(),
						event.aggregateId(), e);
				published.policyNotFulfilled();
			}
		}
		return fulfilled.get();
	}

}
