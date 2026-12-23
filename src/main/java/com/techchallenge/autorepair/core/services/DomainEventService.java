package com.techchallenge.autorepair.core.services;

import java.util.List;

import com.techchallenge.autorepair.core.domain.base.events.DomainEvent;

/**
 * Publicação dos eventos de domínio (ADR-0031). A Application publica os eventos de um
 * comando depois de gravá-lo, fora da transação: as políticas que reagem a eles (os
 * e-mails ao cliente) só rodam sobre o que já foi confirmado, e uma falha delas não
 * desfaz o comando (ADR-0026). A publicação é síncrona e em memória; os eventos não são
 * gravados.
 */
public interface DomainEventService {

	/**
	 * Publica os eventos, na ordem, para as políticas que reagem a eles. Devolve se todas
	 * as políticas que reagiram foram cumpridas (ex.: o e-mail ao cliente saiu); sem
	 * nenhuma política, devolve {@code true}.
	 */
	boolean publish(List<DomainEvent> events);

}
