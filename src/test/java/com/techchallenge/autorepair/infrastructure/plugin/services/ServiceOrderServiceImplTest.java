package com.techchallenge.autorepair.infrastructure.plugin.services;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import com.techchallenge.autorepair.core.domain.base.query.pagination.Page;
import com.techchallenge.autorepair.core.domain.base.query.pagination.Pagination;
import com.techchallenge.autorepair.core.domain.entities.ServiceOrder;
import com.techchallenge.autorepair.core.domain.enums.ServiceOrderStatus;
import com.techchallenge.autorepair.core.domain.results.AverageExecutionTimeResult;
import com.techchallenge.autorepair.core.domain.results.ServiceOrderSummaryResult;
import com.techchallenge.autorepair.core.domain.valueobjects.Period;
import com.techchallenge.autorepair.core.repositories.ServiceOrderRepository;
import com.techchallenge.autorepair.infrastructure.plugin.security.QuoteDecisionTokens;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/** As operações técnicas da ordem de serviço vão ao repositório do agregado. */
@ExtendWith(MockitoExtension.class)
class ServiceOrderServiceImplTest {

	private static final UUID VEHICLE_ID = UUID.randomUUID();

	@Mock
	private ServiceOrderRepository repository;

	private final QuoteDecisionTokens quoteDecisionTokens = new QuoteDecisionTokens(new SecureRandom());

	private ServiceOrderServiceImpl service;

	@BeforeEach
	void setUp() {
		service = new ServiceOrderServiceImpl(repository, quoteDecisionTokens);
	}

	@Test
	void shouldFindTheWholeOrderThroughTheRepository() {
		ServiceOrder order = ServiceOrder.open(UUID.randomUUID(), VEHICLE_ID, null, Instant.now(), UUID.randomUUID());
		when(repository.findById(order.getId())).thenReturn(Optional.of(order));

		assertThat(service.findServiceOrder(order.getId())).containsSame(order);
	}

	@Test
	void shouldTellWhetherTheVehicleHasAnOpenOrder() {
		when(repository.hasOpenServiceOrder(VEHICLE_ID)).thenReturn(true);

		assertThat(service.hasOpenServiceOrder(VEHICLE_ID)).isTrue();
	}

	@Test
	void shouldSaveThroughTheRepository() {
		ServiceOrder opened = ServiceOrder.open(UUID.randomUUID(), VEHICLE_ID, null, Instant.now(), UUID.randomUUID());
		ServiceOrder saved = new ServiceOrder(opened.getId(), opened.getCustomerId(), opened.getVehicleId(), null,
				opened.getStatus(), null, opened.getOpenedAt(), null, null, null, null, null, null, opened.getRepairJobs(),
				opened.getInventoryItems(), null, opened.getStatusHistory(), 0L);
		when(repository.save(opened)).thenReturn(saved);

		assertThat(service.save(opened)).isSameAs(saved);
	}

	@Test
	void shouldFindTheOrderByTheHashOfTheDecisionToken() {
		UUID orderId = UUID.randomUUID();
		String token = quoteDecisionTokens.generate();
		when(repository.findIdByQuoteDecisionTokenHash(quoteDecisionTokens.hash(token))).thenReturn(Optional.of(orderId));

		assertThat(service.findServiceOrderIdByQuoteDecisionToken(token)).contains(orderId);
	}

	@Test
	void shouldSearchTheOrdersThroughTheRepository() {
		Pagination firstPage = new Pagination(0, 20);
		Page<ServiceOrderSummaryResult> page = new Page<>(List.of(), firstPage, 0);
		UUID customerId = UUID.randomUUID();
		when(repository.search(Set.of(ServiceOrderStatus.RECEIVED), customerId, VEHICLE_ID, firstPage))
			.thenReturn(page);

		assertThat(service.search(Set.of(ServiceOrderStatus.RECEIVED), customerId, VEHICLE_ID, firstPage))
			.isSameAs(page);
	}

	@Test
	void shouldFindTheOrdersOfTheCustomerVehicleThroughTheRepository() {
		UUID customerId = UUID.randomUUID();
		List<ServiceOrder> orders = List.of();
		when(repository.findByCustomerAndVehicle(customerId, VEHICLE_ID)).thenReturn(orders);

		assertThat(service.findServiceOrdersOfCustomerVehicle(customerId, VEHICLE_ID)).isSameAs(orders);
	}

	@Test
	void shouldCalculateTheAverageExecutionTimeThroughTheRepository() {
		Period period = new Period(null, null);
		AverageExecutionTimeResult average = new AverageExecutionTimeResult(Duration.ofHours(2), 3);
		when(repository.calculateAverageExecutionTime(period)).thenReturn(average);

		assertThat(service.calculateAverageExecutionTime(period)).isSameAs(average);
	}

}
