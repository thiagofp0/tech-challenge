package com.techchallenge.autorepair.infrastructure.plugin.repositories;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.techchallenge.autorepair.core.domain.base.query.pagination.Page;
import com.techchallenge.autorepair.core.domain.base.query.pagination.Pagination;
import com.techchallenge.autorepair.core.domain.entities.RepairJob;
import com.techchallenge.autorepair.core.repositories.RepairJobRepository;
import com.techchallenge.autorepair.infrastructure.dto.database.RepairJobDbModel;
import com.techchallenge.autorepair.infrastructure.mappers.RepairJobMapper;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.core.simple.JdbcClient.StatementSpec;
import org.springframework.stereotype.Repository;

/**
 * Serviços do catálogo na tabela {@code repair_job}. Os SQL ficam em {@code sql/}, no
 * mesmo pacote desta classe, em {@code src/main/resources}.
 * <p>
 * Atualização e exclusão conferem a versão lida (lock otimista): se outra operação mudou
 * o serviço nesse meio-tempo, nada é gravado e sai uma
 * {@link OptimisticLockingFailureException} (409 na API).
 */
@Repository
public class JdbcRepairJobRepositoryImpl implements RepairJobRepository {

	private static final String FIND_BY_ID_SQL = load("find_repair_job_by_id.sql");
	private static final String FIND_ID_BY_NAME_SQL = load("find_repair_job_id_by_name.sql");
	private static final String IS_USED_IN_ANY_SERVICE_ORDER_SQL = load(
			"exists_service_order_service_by_repair_job.sql");
	private static final String INSERT_SQL = load("insert_repair_job.sql");
	private static final String UPDATE_SQL = load("update_repair_job.sql");
	private static final String DELETE_SQL = load("delete_repair_job.sql");
	private static final String SEARCH_SQL = load("search_repair_jobs.sql");
	private static final String COUNT_SQL = load("count_repair_jobs.sql");

	private final JdbcClient jdbcClient;

	public JdbcRepairJobRepositoryImpl(JdbcClient jdbcClient) {
		this.jdbcClient = jdbcClient;
	}

	@Override
	public Optional<RepairJob> findById(UUID id) {
		return jdbcClient.sql(FIND_BY_ID_SQL)
			.param("id", id)
			.query(RepairJobDbModel.class)
			.optional()
			.map(RepairJobMapper::toDomain);
	}

	@Override
	public Optional<UUID> findIdByName(String name) {
		return jdbcClient.sql(FIND_ID_BY_NAME_SQL).param("name", name).query(UUID.class).optional();
	}

	@Override
	public boolean isUsedInAnyServiceOrder(UUID id) {
		return jdbcClient.sql(IS_USED_IN_ANY_SERVICE_ORDER_SQL)
			.param("repairJobId", id)
			.query(Boolean.class)
			.single();
	}

	@Override
	public RepairJob save(RepairJob repairJob) {
		if (repairJob.getVersion() == null) {
			withRepairJobParams(jdbcClient.sql(INSERT_SQL), repairJob).update();
			return withVersion(repairJob, 0L);
		}
		int updated = withRepairJobParams(jdbcClient.sql(UPDATE_SQL), repairJob)
			.param("version", repairJob.getVersion())
			.update();
		if (updated == 0) {
			throw conflict(repairJob);
		}
		return withVersion(repairJob, repairJob.getVersion() + 1);
	}

	@Override
	public void delete(RepairJob repairJob) {
		int deleted = jdbcClient.sql(DELETE_SQL)
			.param("id", repairJob.getId())
			.param("version", repairJob.getVersion())
			.update();
		if (deleted == 0) {
			throw conflict(repairJob);
		}
	}

	@Override
	public Page<RepairJob> search(String nameContains, Boolean active, Pagination pagination) {
		String namePattern = LikePatterns.contains(nameContains);
		List<RepairJob> repairJobs = jdbcClient.sql(SEARCH_SQL)
			.param("active", active)
			.param("namePattern", namePattern)
			.param("limit", pagination.size())
			.param("offset", pagination.offset())
			.query(RepairJobDbModel.class)
			.list()
			.stream()
			.map(RepairJobMapper::toDomain)
			.toList();
		long total = jdbcClient.sql(COUNT_SQL)
			.param("active", active)
			.param("namePattern", namePattern)
			.query(Long.class)
			.single();
		return new Page<>(repairJobs, pagination, total);
	}

	private static StatementSpec withRepairJobParams(StatementSpec statement, RepairJob repairJob) {
		return statement.param("id", repairJob.getId())
			.param("name", repairJob.getName())
			.param("description", repairJob.getDescription())
			.param("price", repairJob.getPrice().amount())
			.param("active", repairJob.isActive());
	}

	private static RepairJob withVersion(RepairJob repairJob, long version) {
		return new RepairJob(repairJob.getId(), repairJob.getName(), repairJob.getDescription(), repairJob.getPrice(),
				repairJob.isActive(), version);
	}

	private static OptimisticLockingFailureException conflict(RepairJob repairJob) {
		return new OptimisticLockingFailureException(
				"RepairJob " + repairJob.getId() + " não está mais na versão " + repairJob.getVersion());
	}

	private static String load(String file) {
		return SqlFiles.load(JdbcRepairJobRepositoryImpl.class, "sql/" + file);
	}

}
