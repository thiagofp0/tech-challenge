package com.techchallenge.autorepair.infrastructure.plugin.events;

import java.util.Objects;
import java.util.concurrent.atomic.AtomicBoolean;

import com.techchallenge.autorepair.core.domain.base.events.DomainEvent;
import org.springframework.core.ResolvableType;
import org.springframework.core.ResolvableTypeProvider;

/**
 * O envelope com que um evento de domínio circula no Spring (ADR-0031). O evento do core
 * continua imutável; o envelope leva junto o resultado da publicação, compartilhado pelos
 * eventos de um mesmo comando, onde os listeners marcam a política que não foi cumprida
 * (o e-mail que não saiu, por exemplo). Informa o tipo do evento ao Spring
 * ({@link ResolvableTypeProvider}), para que um listener de
 * {@code PublishedDomainEvent<QuoteGenerated>} só receba esse evento.
 */
public final class PublishedDomainEvent<E extends DomainEvent> implements ResolvableTypeProvider {

	private final E event;

	private final AtomicBoolean fulfilled;

	PublishedDomainEvent(E event, AtomicBoolean fulfilled) {
		this.event = Objects.requireNonNull(event);
		this.fulfilled = Objects.requireNonNull(fulfilled);
	}

	public E getEvent() {
		return event;
	}

	/** Marca que uma política que reage a este evento não foi cumprida. */
	public void policyNotFulfilled() {
		fulfilled.set(false);
	}

	@Override
	public ResolvableType getResolvableType() {
		return ResolvableType.forClassWithGenerics(getClass(), ResolvableType.forInstance(event));
	}

}
