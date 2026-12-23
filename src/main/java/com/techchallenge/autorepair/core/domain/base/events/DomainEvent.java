package com.techchallenge.autorepair.core.domain.base.events;

import java.time.Instant;
import java.util.UUID;

/**
 * Fato de negócio que já aconteceu num agregado ("EV" do Event Storming; ADR-0031): nome
 * no passado, imutável, com o id do agregado e o momento em que aconteceu. A Application
 * cria os eventos de cada comando e os publica depois da gravação pelo
 * {@code DomainEventService}; as políticas que reagem a eles (efeitos externos, como os
 * e-mails ao cliente) rodam depois do commit.
 */
public interface DomainEvent {

	/** O agregado em que o fato aconteceu. */
	UUID aggregateId();

	/** O momento do fato. */
	Instant occurredAt();

}
