package com.techchallenge.autorepair.infrastructure.plugin.services;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.techchallenge.autorepair.core.domain.base.query.pagination.Page;
import com.techchallenge.autorepair.core.domain.base.query.pagination.Pagination;
import com.techchallenge.autorepair.core.domain.entities.Vehicle;
import com.techchallenge.autorepair.core.domain.valueobjects.LicensePlate;
import com.techchallenge.autorepair.core.domain.valueobjects.ModelYear;
import com.techchallenge.autorepair.core.repositories.VehicleRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/** As operações técnicas do veículo vão ao repositório do agregado. */
@ExtendWith(MockitoExtension.class)
class VehicleServiceImplTest {

	private static final UUID CUSTOMER_ID = UUID.randomUUID();
	private static final LicensePlate PLATE = LicensePlate.of("ABC1D23");
	private static final Vehicle VEHICLE = Vehicle.register(CUSTOMER_ID, PLATE, "Fiat", "Argo", ModelYear.of(2022));

	@Mock
	private VehicleRepository repository;

	@InjectMocks
	private VehicleServiceImpl service;

	@Test
	void shouldFindTheVehicleAndTheIdByPlate() {
		when(repository.findById(VEHICLE.getId())).thenReturn(Optional.of(VEHICLE));
		when(repository.findIdByLicensePlate(PLATE)).thenReturn(Optional.of(VEHICLE.getId()));

		assertThat(service.findVehicle(VEHICLE.getId())).contains(VEHICLE);
		assertThat(service.findVehicleIdByLicensePlate(PLATE)).contains(VEHICLE.getId());
	}

	@Test
	void shouldTellWhetherTheVehicleHasServiceOrders() {
		when(repository.hasAnyServiceOrder(VEHICLE.getId())).thenReturn(true);

		assertThat(service.hasAnyServiceOrder(VEHICLE.getId())).isTrue();
	}

	@Test
	void shouldSaveAndDeleteThroughTheRepository() {
		Vehicle saved = new Vehicle(VEHICLE.getId(), CUSTOMER_ID, PLATE, "Fiat", "Argo", ModelYear.of(2022), 0L);
		when(repository.save(VEHICLE)).thenReturn(saved);

		assertThat(service.save(VEHICLE)).isSameAs(saved);
		service.delete(saved);
		verify(repository).delete(saved);
	}

	@Test
	void shouldSearchThroughTheRepository() {
		Pagination pagination = Pagination.firstPage();
		Page<Vehicle> page = new Page<>(List.of(VEHICLE), pagination, 1);
		when(repository.search(CUSTOMER_ID, PLATE, pagination)).thenReturn(page);

		assertThat(service.search(CUSTOMER_ID, PLATE, pagination)).isSameAs(page);
	}

}
