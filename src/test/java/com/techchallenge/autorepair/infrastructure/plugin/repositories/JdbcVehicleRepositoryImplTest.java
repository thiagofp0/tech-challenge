package com.techchallenge.autorepair.infrastructure.plugin.repositories;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.UUID;

import com.techchallenge.autorepair.core.domain.base.query.pagination.Page;
import com.techchallenge.autorepair.core.domain.base.query.pagination.Pagination;
import com.techchallenge.autorepair.core.domain.entities.Vehicle;
import com.techchallenge.autorepair.core.domain.valueobjects.LicensePlate;
import com.techchallenge.autorepair.core.domain.valueobjects.ModelYear;
import com.techchallenge.autorepair.infrastructure.plugin.config.database.PostgresTestcontainersConfig;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jdbc.test.autoconfigure.DataJdbcTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.jdbc.core.simple.JdbcClient;

/**
 * Persistência do veículo num PostgreSQL real (Testcontainers). Cada teste roda numa
 * transação desfeita no fim; mesmo assim, cada teste cria os próprios clientes e usa
 * placas aleatórias, porque outros testes gravam veículos no mesmo banco.
 */
@DataJdbcTest
@Import({ PostgresTestcontainersConfig.class, JdbcVehicleRepositoryImpl.class })
class JdbcVehicleRepositoryImplTest {

	private static final ModelYear YEAR = ModelYear.of(2022);

	@Autowired
	private JdbcVehicleRepositoryImpl repository;

	@Autowired
	private JdbcClient jdbcClient;

	private UUID customerId;

	@BeforeEach
	void newCustomer() {
		customerId = ServiceOrderTestFixtures.insertCustomer(jdbcClient);
	}

	@Test
	void shouldInsertANewVehicleWithVersionZeroAndFindIt() {
		Vehicle vehicle = vehicle(randomPlate());

		assertThat(repository.save(vehicle).getVersion()).isZero();

		Vehicle found = repository.findById(vehicle.getId()).orElseThrow();
		assertThat(found.getCustomerId()).isEqualTo(customerId);
		assertThat(found.getLicensePlate()).isEqualTo(vehicle.getLicensePlate());
		assertThat(found.getBrand()).isEqualTo("Fiat");
		assertThat(found.getModel()).isEqualTo("Argo");
		assertThat(found.getModelYear()).isEqualTo(YEAR);
		assertThat(found.getVersion()).isZero();
	}

	@Test
	void shouldNotFindAnUnknownVehicle() {
		assertThat(repository.findById(UUID.randomUUID())).isEmpty();
	}

	@Test
	void shouldUpdateTheDetailsAndTheOwnerIncrementingTheVersion() {
		Vehicle saved = repository.save(vehicle(randomPlate()));
		UUID newOwnerId = ServiceOrderTestFixtures.insertCustomer(jdbcClient);
		LicensePlate newPlate = randomPlate();
		Vehicle changed = new Vehicle(saved.getId(), newOwnerId, newPlate, "VW", "Gol", ModelYear.of(2010),
				saved.getVersion());

		assertThat(repository.save(changed).getVersion()).isEqualTo(1L);

		Vehicle found = repository.findById(saved.getId()).orElseThrow();
		assertThat(found.getCustomerId()).isEqualTo(newOwnerId);
		assertThat(found.getLicensePlate()).isEqualTo(newPlate);
		assertThat(found.getBrand()).isEqualTo("VW");
		assertThat(found.getModel()).isEqualTo("Gol");
		assertThat(found.getModelYear()).isEqualTo(ModelYear.of(2010));
		assertThat(found.getVersion()).isEqualTo(1L);
	}

	@Test
	void shouldNotUpdateFromAStaleVersion() {
		Vehicle saved = repository.save(vehicle(randomPlate()));
		repository.save(saved);

		assertThatThrownBy(() -> repository.save(saved)).isInstanceOf(OptimisticLockingFailureException.class);
	}

	@Test
	void shouldDeleteTheVehicle() {
		Vehicle saved = repository.save(vehicle(randomPlate()));

		repository.delete(saved);

		assertThat(repository.findById(saved.getId())).isEmpty();
	}

	@Test
	void shouldNotDeleteFromAStaleVersion() {
		Vehicle saved = repository.save(vehicle(randomPlate()));
		repository.save(saved);

		assertThatThrownBy(() -> repository.delete(saved)).isInstanceOf(OptimisticLockingFailureException.class);
		assertThat(repository.findById(saved.getId())).isPresent();
	}

	@Test
	void shouldNotDeleteAVehicleWithAServiceOrder() {
		Vehicle saved = repository.save(vehicle(randomPlate()));
		ServiceOrderTestFixtures.insertServiceOrder(jdbcClient, customerId, saved.getId());

		assertThatThrownBy(() -> repository.delete(saved)).isInstanceOf(DataIntegrityViolationException.class);
	}

	@Test
	void shouldNotInsertAVehicleOfAnUnknownCustomer() {
		Vehicle orphan = Vehicle.register(UUID.randomUUID(), randomPlate(), "Fiat", "Argo", YEAR);

		assertThatThrownBy(() -> repository.save(orphan)).isInstanceOf(DataIntegrityViolationException.class);
	}

	@Test
	void shouldFindTheIdByPlate() {
		Vehicle saved = repository.save(vehicle(randomPlate()));

		assertThat(repository.findIdByLicensePlate(saved.getLicensePlate())).contains(saved.getId());
		assertThat(repository.findIdByLicensePlate(randomPlate())).isEmpty();
	}

	@Test
	void shouldNotInsertTwoVehiclesWithTheSamePlateEvenForDifferentCustomers() {
		Vehicle saved = repository.save(vehicle(randomPlate()));
		UUID otherCustomerId = ServiceOrderTestFixtures.insertCustomer(jdbcClient);

		assertThatThrownBy(() -> repository
			.save(Vehicle.register(otherCustomerId, saved.getLicensePlate(), "VW", "Gol", YEAR)))
			.isInstanceOf(DuplicateKeyException.class);
	}

	@Test
	void shouldTellWhetherTheVehicleHasServiceOrders() {
		Vehicle withOrder = repository.save(vehicle(randomPlate()));
		Vehicle withoutOrder = repository.save(vehicle(randomPlate()));
		ServiceOrderTestFixtures.insertServiceOrder(jdbcClient, customerId, withOrder.getId());

		assertThat(repository.hasAnyServiceOrder(withOrder.getId())).isTrue();
		assertThat(repository.hasAnyServiceOrder(withoutOrder.getId())).isFalse();
	}

	@Test
	void shouldListTheVehiclesOfTheCustomerOrderedByPlate() {
		Vehicle second = repository.save(vehicle(randomPlate()));
		Vehicle first = repository.save(vehicle(randomPlate()));
		UUID otherCustomerId = ServiceOrderTestFixtures.insertCustomer(jdbcClient);
		repository.save(Vehicle.register(otherCustomerId, randomPlate(), "VW", "Gol", YEAR));

		Page<Vehicle> page = repository.search(customerId, null, Pagination.firstPage());

		assertThat(page.items()).containsExactlyInAnyOrder(first, second);
		assertThat(page.items().get(0).getLicensePlate().value())
			.isLessThan(page.items().get(1).getLicensePlate().value());
		assertThat(page.totalItems()).isEqualTo(2);
	}

	@Test
	void shouldSearchThePlateAmongTheVehiclesOfTheCustomer() {
		Vehicle argo = repository.save(vehicle(randomPlate()));
		UUID otherCustomerId = ServiceOrderTestFixtures.insertCustomer(jdbcClient);

		assertThat(repository.search(customerId, argo.getLicensePlate(), Pagination.firstPage()).items())
			.containsExactly(argo);
		assertThat(repository.search(otherCustomerId, argo.getLicensePlate(), Pagination.firstPage()).totalItems())
			.isZero();
		assertThat(repository.search(null, argo.getLicensePlate(), Pagination.firstPage()).items())
			.containsExactly(argo);
		assertThat(repository.search(customerId, randomPlate(), Pagination.firstPage()).totalItems()).isZero();
	}

	@Test
	void shouldPaginateKeepingTheTotal() {
		for (int i = 0; i < 5; i++) {
			repository.save(vehicle(randomPlate()));
		}

		Page<Vehicle> secondPage = repository.search(customerId, null, new Pagination(1, 2));

		assertThat(secondPage.items()).hasSize(2);
		assertThat(secondPage.totalItems()).isEqualTo(5);
		assertThat(secondPage.totalPages()).isEqualTo(3);
	}

	private Vehicle vehicle(LicensePlate plate) {
		return Vehicle.register(customerId, plate, "Fiat", "Argo", YEAR);
	}

	private static LicensePlate randomPlate() {
		return LicensePlate.of(ServiceOrderTestFixtures.randomLicensePlate());
	}

}
