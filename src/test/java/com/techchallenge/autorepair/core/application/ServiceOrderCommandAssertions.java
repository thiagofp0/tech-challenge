package com.techchallenge.autorepair.core.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import com.techchallenge.autorepair.core.domain.base.events.DomainEvent;
import com.techchallenge.autorepair.core.domain.entities.ServiceOrder;
import com.techchallenge.autorepair.core.domain.entities.ServiceOrderStatusChange;
import com.techchallenge.autorepair.core.domain.enums.ServiceOrderAction;
import com.techchallenge.autorepair.core.domain.enums.ServiceOrderStatus;
import com.techchallenge.autorepair.core.domain.exceptions.InvalidServiceOrderTransitionException;
import com.techchallenge.autorepair.core.services.DomainEventService;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.mockito.ArgumentCaptor;

/** O que os testes das Applications da OS conferem em comum: eventos, histórico e transições recusadas. */
@NoArgsConstructor(access = AccessLevel.PRIVATE)
final class ServiceOrderCommandAssertions {

	/** Os eventos que o comando publicou, na ordem, depois de gravar (ADR-0031). */
	@SuppressWarnings("unchecked")
	static List<DomainEvent> publishedEvents(DomainEventService domainEventService) {
		ArgumentCaptor<List<DomainEvent>> events = ArgumentCaptor.forClass(List.class);
		verify(domainEventService).publish(events.capture());
		return events.getValue();
	}

	/**
	 * O histórico da OS ganhou só uma transição, no fim, a partir do status anterior, com a
	 * data e o funcionário informados (issue #35); as transições anteriores ficaram iguais.
	 */
	static void assertTransitionAdded(ServiceOrder before, ServiceOrder after, ServiceOrderStatus toStatus,
			Instant changedAt, UUID changedBy) {
		List<ServiceOrderStatusChange> history = after.getStatusHistory();
		assertThat(history).hasSize(before.getStatusHistory().size() + 1);
		assertThat(history.subList(0, history.size() - 1)).isEqualTo(before.getStatusHistory());
		assertThat(history.getLast()).satisfies(change -> {
			assertThat(change.getFromStatus()).isEqualTo(before.getStatus());
			assertThat(change.getToStatus()).isEqualTo(toStatus);
			assertThat(change.getChangedAt()).isEqualTo(changedAt);
			assertThat(change.getChangedBy()).isEqualTo(changedBy);
		});
	}

	/**
	 * A ação foi recusada como transição inválida: a exceção traz o status atual e a ação
	 * tentada, e a mensagem cita o status e termina com a dica.
	 */
	static void assertInvalidTransition(ThrowingCallable action, ServiceOrderStatus currentStatus,
			ServiceOrderAction attemptedAction, String hint) {
		assertThatThrownBy(action).isInstanceOfSatisfying(InvalidServiceOrderTransitionException.class, ex -> {
			assertThat(ex.getCurrentStatus()).isEqualTo(currentStatus);
			assertThat(ex.getAttemptedAction()).isEqualTo(attemptedAction);
			assertThat(ex).hasMessageStartingWith("Não é possível " + attemptedAction.getDescription())
				.hasMessageContaining("\"" + currentStatus.getDescription() + "\"")
				.hasMessageEndingWith(hint);
		});
	}

}
