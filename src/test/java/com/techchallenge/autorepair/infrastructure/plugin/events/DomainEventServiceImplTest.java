package com.techchallenge.autorepair.infrastructure.plugin.events;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import com.techchallenge.autorepair.core.application.CustomerNotificationApplication;
import com.techchallenge.autorepair.core.domain.base.events.DomainEvent;
import com.techchallenge.autorepair.core.domain.enums.ServiceOrderStatus;
import com.techchallenge.autorepair.core.domain.events.DiagnosisFinished;
import com.techchallenge.autorepair.core.domain.events.QuoteApproved;
import com.techchallenge.autorepair.core.domain.events.QuoteGenerated;
import com.techchallenge.autorepair.core.domain.events.ServiceOrderStatusChanged;
import com.techchallenge.autorepair.core.domain.valueobjects.Money;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.event.EventListener;

/**
 * A publicação dos eventos num contexto Spring de verdade, com os listeners de
 * {@code plugin/events}: cada envelope chega só ao listener do seu tipo de evento, e o
 * resultado diz se as políticas foram cumpridas.
 */
class DomainEventServiceImplTest {

	private static final UUID ORDER = UUID.randomUUID();
	private static final Instant AT = Instant.parse("2026-12-19T13:00:00Z");

	private final QuoteGenerated quoteGenerated = new QuoteGenerated(ORDER, Money.of(new BigDecimal("484.75")), AT);
	private final ServiceOrderStatusChanged finished = new ServiceOrderStatusChanged(ORDER,
			ServiceOrderStatus.IN_PROGRESS, ServiceOrderStatus.FINISHED, UUID.randomUUID(), AT);

	private CustomerNotificationApplication customerNotificationApplication;
	private EventRecorder recorder;
	private AnnotationConfigApplicationContext context;
	private DomainEventServiceImpl domainEventService;

	/** Guarda, na ordem, os eventos que chegaram aos listeners. */
	static class EventRecorder {

		final List<DomainEvent> received = new ArrayList<>();

		RuntimeException failure;

		@EventListener
		public void record(PublishedDomainEvent<?> published) {
			received.add(published.getEvent());
			if (failure != null && published.getEvent() instanceof QuoteApproved) {
				throw failure;
			}
		}

	}

	@BeforeEach
	void setUp() {
		customerNotificationApplication = mock(CustomerNotificationApplication.class);
		recorder = new EventRecorder();
		context = new AnnotationConfigApplicationContext();
		context.registerBean(CustomerNotificationApplication.class, () -> customerNotificationApplication);
		context.registerBean(EventRecorder.class, () -> recorder);
		context.register(DomainEventServiceImpl.class, CustomerNotificationListener.class,
				DomainEventLogListener.class);
		context.refresh();
		domainEventService = context.getBean(DomainEventServiceImpl.class);
	}

	@AfterEach
	void tearDown() {
		context.close();
	}

	@Test
	void shouldDeliverEveryEventInTheOrderOfTheCommand() {
		DiagnosisFinished diagnosisFinished = new DiagnosisFinished(ORDER, UUID.randomUUID(), AT);
		when(customerNotificationApplication.sendQuoteForApproval(any())).thenReturn(true);

		assertThat(domainEventService.publish(List.of(diagnosisFinished, quoteGenerated))).isTrue();

		assertThat(recorder.received).containsExactly(diagnosisFinished, quoteGenerated);
	}

	@Test
	void shouldRouteEachEventOnlyToThePolicyThatReactsToIt() {
		when(customerNotificationApplication.sendQuoteForApproval(quoteGenerated)).thenReturn(true);
		when(customerNotificationApplication.notifyServiceOrderFinished(finished)).thenReturn(true);

		assertThat(domainEventService.publish(List.of(quoteGenerated, finished))).isTrue();

		InOrder inOrder = inOrder(customerNotificationApplication);
		inOrder.verify(customerNotificationApplication).sendQuoteForApproval(quoteGenerated);
		inOrder.verify(customerNotificationApplication).notifyServiceOrderFinished(finished);
	}

	@Test
	void shouldBeFulfilledWhenNoPolicyReacts() {
		assertThat(domainEventService.publish(List.of(new QuoteApproved(ORDER, AT)))).isTrue();

		verifyNoInteractions(customerNotificationApplication);
	}

	@Test
	void shouldBeFulfilledWhenThereIsNothingToPublish() {
		assertThat(domainEventService.publish(List.of())).isTrue();
	}

	@Test
	void shouldNotBeFulfilledWhenAPolicyIsNotFulfilled() {
		when(customerNotificationApplication.sendQuoteForApproval(quoteGenerated)).thenReturn(false);
		when(customerNotificationApplication.notifyServiceOrderFinished(finished)).thenReturn(true);

		assertThat(domainEventService.publish(List.of(quoteGenerated, finished))).isFalse();

		verify(customerNotificationApplication).notifyServiceOrderFinished(finished);
	}

	@Test
	void shouldKeepPublishingTheOtherEventsWhenAListenerFails() {
		recorder.failure = new IllegalStateException("listener fora do ar");
		QuoteApproved approved = new QuoteApproved(ORDER, AT);
		when(customerNotificationApplication.notifyServiceOrderFinished(finished)).thenReturn(true);

		assertThat(domainEventService.publish(List.of(approved, finished))).isFalse();

		assertThat(recorder.received).containsExactly(approved, finished);
		verify(customerNotificationApplication).notifyServiceOrderFinished(finished);
	}

}
