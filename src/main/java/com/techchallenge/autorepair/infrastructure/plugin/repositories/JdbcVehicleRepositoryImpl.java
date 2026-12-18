package com.techchallenge.autorepair.infrastructure.plugin.repositories;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.techchallenge.autorepair.core.domain.base.query.pagination.Page;
import com.techchallenge.autorepair.core.domain.base.query.pagination.Pagination;
import com.techchallenge.autorepair.core.domain.entities.Vehicle;
import com.techchallenge.autorepair.core.domain.valueobjects.LicensePlate;
import com.techchallenge.autorepair.core.repositories.VehicleRepository;
import com.techchallenge.autorepair.infrastructure.dto.database.VehicleDbModel;
import com.techchallenge.autorepair.infrastructure.mappers.VehicleMapper;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.core.simple.JdbcClient.StatementSpec;
import org.springframework.stereotype.Repository;

/**
 * Veículos na tabela {@code vehicle}. Os SQL ficam em {@code sql/}, no mesmo pacote desta
 * classe, em {@code src/main/resources}.
 * <p>
 * Atualização e exclusão conferem a versão lida (lock otimista): se outra operação mudou
 * o veículo nesse meio-tempo, nada é gravado e sai uma
 * {@link OptimisticLockingFailureException} (409 na API).
 */
@Repository
public class JdbcVehicleRepositoryImpl implements VehicleRepository {

	private static final String FIND_BY_ID_SQL = load("find_vehicle_by_id.sql");
	private static final String FIND_ID_BY_LICENSE_PLATE_SQL = load("find_vehicle_id_by_license_plate.sql");
	private static final String HAS_ANY_SERVICE_ORDER_SQL = load("exists_service_order_by_vehicle.sql");
	private static final String INSERT_SQL = load("insert_vehicle.sql");
	private static final String UPDATE_SQL = load("update_vehicle.sql");
	private static final String DELETE_SQL = load("delete_vehicle.sql");
	private static final String SEARCH_SQL = load("search_vehicles.sql");
	private static final String COUNT_SQL = load("count_vehicles.sql");

	private final JdbcClient jdbcClient;

	public JdbcVehicleRepositoryImpl(JdbcClient jdbcClient) {
		this.jdbcClient = jdbcClient;
	}

	@Override
	public Optional<Vehicle> findById(UUID id) {
		return jdbcClient.sql(FIND_BY_ID_SQL)
			.param("id", id)
			.query(VehicleDbModel.class)
			.optional()
			.map(VehicleMapper::toDomain);
	}

	@Override
	public Optional<UUID> findIdByLicensePlate(LicensePlate licensePlate) {
		return jdbcClient.sql(FIND_ID_BY_LICENSE_PLATE_SQL)
			.param("licensePlate", licensePlate.value())
			.query(UUID.class)
			.optional();
	}

	@Override
	public boolean hasAnyServiceOrder(UUID id) {
		return jdbcClient.sql(HAS_ANY_SERVICE_ORDER_SQL).param("vehicleId", id).query(Boolean.class).single();
	}

	@Override
	public Vehicle save(Vehicle vehicle) {
		if (vehicle.getVersion() == null) {
			withVehicleParams(jdbcClient.sql(INSERT_SQL), vehicle).update();
			return withVersion(vehicle, 0L);
		}
		int updated = withVehicleParams(jdbcClient.sql(UPDATE_SQL), vehicle)
			.param("version", vehicle.getVersion())
			.update();
		if (updated == 0) {
			throw conflict(vehicle);
		}
		return withVersion(vehicle, vehicle.getVersion() + 1);
	}

	@Override
	public void delete(Vehicle vehicle) {
		int deleted = jdbcClient.sql(DELETE_SQL)
			.param("id", vehicle.getId())
			.param("version", vehicle.getVersion())
			.update();
		if (deleted == 0) {
			throw conflict(vehicle);
		}
	}

	@Override
	public Page<Vehicle> search(UUID customerId, LicensePlate licensePlate, Pagination pagination) {
		String plate = licensePlate == null ? null : licensePlate.value();
		List<Vehicle> vehicles = jdbcClient.sql(SEARCH_SQL)
			.param("customerId", customerId)
			.param("licensePlate", plate)
			.param("limit", pagination.size())
			.param("offset", pagination.offset())
			.query(VehicleDbModel.class)
			.list()
			.stream()
			.map(VehicleMapper::toDomain)
			.toList();
		long total = jdbcClient.sql(COUNT_SQL)
			.param("customerId", customerId)
			.param("licensePlate", plate)
			.query(Long.class)
			.single();
		return new Page<>(vehicles, pagination, total);
	}

	private static StatementSpec withVehicleParams(StatementSpec statement, Vehicle vehicle) {
		return statement.param("id", vehicle.getId())
			.param("customerId", vehicle.getCustomerId())
			.param("licensePlate", vehicle.getLicensePlate().value())
			.param("brand", vehicle.getBrand())
			.param("model", vehicle.getModel())
			.param("modelYear", vehicle.getModelYear().value());
	}

	private static Vehicle withVersion(Vehicle vehicle, long version) {
		return new Vehicle(vehicle.getId(), vehicle.getCustomerId(), vehicle.getLicensePlate(), vehicle.getBrand(),
				vehicle.getModel(), vehicle.getModelYear(), version);
	}

	private static OptimisticLockingFailureException conflict(Vehicle vehicle) {
		return new OptimisticLockingFailureException(
				"Vehicle " + vehicle.getId() + " não está mais na versão " + vehicle.getVersion());
	}

	private static String load(String file) {
		return SqlFiles.load(JdbcVehicleRepositoryImpl.class, "sql/" + file);
	}

}
