package com.techchallenge.autorepair.infrastructure.plugin.services;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import com.techchallenge.autorepair.core.domain.entities.ServiceOrder;
import com.techchallenge.autorepair.core.repositories.ServiceOrderRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/** As operações técnicas da ordem de serviço vão ao repositório do agregado. */
@ExtendWith(MockitoExtension.class)
class ServiceOrderServiceImplTest {

	private static final UUID VEHICLE_ID = UUID.randomUUID();

	@Mock
	private ServiceOrderRepository repository;

	@InjectMocks
	private ServiceOrderServiceImpl service;

	@Test
	void shouldFindTheWholeOrderThroughTheRepository() {
		ServiceOrder order = ServiceOrder.open(UUID.randomUUID(), VEHICLE_ID, null, Instant.now());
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
		ServiceOrder opened = ServiceOrder.open(UUID.randomUUID(), VEHICLE_ID, null, Instant.now());
		ServiceOrder saved = new ServiceOrder(opened.getId(), opened.getCustomerId(), opened.getVehicleId(), null,
				opened.getStatus(), null, opened.getOpenedAt(), null, null, null, null, null, null, opened.getRepairJobs(),
				opened.getInventoryItems(), null, 0L);
		when(repository.save(opened)).thenReturn(saved);

		assertThat(service.save(opened)).isSameAs(saved);
	}

}
