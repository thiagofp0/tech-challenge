package com.techchallenge.autorepair.infrastructure.plugin.repositories;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.util.UUID;

import com.techchallenge.autorepair.core.domain.base.query.pagination.Page;
import com.techchallenge.autorepair.core.domain.base.query.pagination.Pagination;
import com.techchallenge.autorepair.core.domain.entities.RepairJob;
import com.techchallenge.autorepair.core.domain.valueobjects.Money;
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
 * Persistência do catálogo de serviços num PostgreSQL real (Testcontainers). Cada teste
 * roda numa transação desfeita no fim; mesmo assim, os nomes levam um prefixo único,
 * porque outros testes gravam serviços no mesmo banco.
 */
@DataJdbcTest
@Import({ PostgresTestcontainersConfig.class, JdbcRepairJobRepositoryImpl.class })
class JdbcRepairJobRepositoryImplTest {

	private static final Money PRICE = Money.of(new BigDecimal("150.505"));

	@Autowired
	private JdbcRepairJobRepositoryImpl repository;

	@Autowired
	private JdbcClient jdbcClient;

	private String prefix;

	@BeforeEach
	void uniquePrefix() {
		prefix = "t" + UUID.randomUUID().toString().substring(0, 8) + " ";
	}

	@Test
	void shouldInsertANewRepairJobWithVersionZeroAndFindIt() {
		RepairJob repairJob = RepairJob.register(prefix + "Troca de óleo", "Inclui a mão de obra", PRICE);

		RepairJob saved = repository.save(repairJob);

		assertThat(saved.getVersion()).isZero();
		RepairJob found = repository.findById(repairJob.getId()).orElseThrow();
		assertThat(found.getName()).isEqualTo(prefix + "Troca de óleo");
		assertThat(found.getDescription()).isEqualTo("Inclui a mão de obra");
		assertThat(found.getPrice()).isEqualTo(PRICE);
		assertThat(found.isActive()).isTrue();
		assertThat(found.getVersion()).isZero();
	}

	@Test
	void shouldNotFindAnUnknownRepairJob() {
		assertThat(repository.findById(UUID.randomUUID())).isEmpty();
	}

	@Test
	void shouldUpdateAndIncrementTheVersion() {
		RepairJob saved = repository.save(repairJob("Troca de óleo"));
		RepairJob changed = new RepairJob(saved.getId(), prefix + "Alinhamento", null, Money.of(BigDecimal.TEN), false,
				saved.getVersion());

		assertThat(repository.save(changed).getVersion()).isEqualTo(1L);

		RepairJob found = repository.findById(saved.getId()).orElseThrow();
		assertThat(found.getName()).isEqualTo(prefix + "Alinhamento");
		assertThat(found.getDescription()).isNull();
		assertThat(found.getPrice()).isEqualTo(Money.of(BigDecimal.TEN));
		assertThat(found.isActive()).isFalse();
		assertThat(found.getVersion()).isEqualTo(1L);
	}

	@Test
	void shouldNotUpdateFromAStaleVersion() {
		RepairJob saved = repository.save(repairJob("Troca de óleo"));
		repository.save(saved);

		assertThatThrownBy(() -> repository.save(saved)).isInstanceOf(OptimisticLockingFailureException.class);
	}

	@Test
	void shouldDeleteTheRepairJob() {
		RepairJob saved = repository.save(repairJob("Troca de óleo"));

		repository.delete(saved);

		assertThat(repository.findById(saved.getId())).isEmpty();
	}

	@Test
	void shouldNotDeleteFromAStaleVersion() {
		RepairJob saved = repository.save(repairJob("Troca de óleo"));
		repository.save(saved);

		assertThatThrownBy(() -> repository.delete(saved)).isInstanceOf(OptimisticLockingFailureException.class);
		assertThat(repository.findById(saved.getId())).isPresent();
	}

	@Test
	void shouldNotDeleteARepairJobUsedInAServiceOrder() {
		RepairJob saved = repository.save(repairJob("Troca de óleo"));
		ServiceOrderTestFixtures.insertServiceOrderWithRepairJob(jdbcClient, saved.getId());

		assertThatThrownBy(() -> repository.delete(saved)).isInstanceOf(DataIntegrityViolationException.class);
	}

	@Test
	void shouldFindTheIdByNameIgnoringCaseIncludingInactive() {
		RepairJob saved = repository.save(new RepairJob(UUID.randomUUID(), prefix + "Troca de Óleo", null, PRICE,
				false, null));

		assertThat(repository.findIdByName((prefix + "TROCA DE ÓLEO").toLowerCase())).contains(saved.getId());
		assertThat(repository.findIdByName(prefix + "Alinhamento")).isEmpty();
	}

	@Test
	void shouldNotInsertTwoRepairJobsWithTheSameNameIgnoringCase() {
		repository.save(repairJob("Troca de óleo"));

		assertThatThrownBy(() -> repository.save(repairJob("TROCA DE ÓLEO")))
			.isInstanceOf(DuplicateKeyException.class);
	}

	@Test
	void shouldTellWhetherTheRepairJobIsInAnyServiceOrder() {
		RepairJob inOrder = repository.save(repairJob("Troca de óleo"));
		RepairJob notInOrder = repository.save(repairJob("Alinhamento"));
		ServiceOrderTestFixtures.insertServiceOrderWithRepairJob(jdbcClient, inOrder.getId());

		assertThat(repository.isUsedInAnyServiceOrder(inOrder.getId())).isTrue();
		assertThat(repository.isUsedInAnyServiceOrder(notInOrder.getId())).isFalse();
	}

	@Test
	void shouldSearchByNameIgnoringCaseOrderedByName() {
		repository.save(repairJob("Troca de filtro"));
		repository.save(repairJob("Alinhamento"));
		repository.save(repairJob("troca de pastilhas"));

		Page<RepairJob> page = repository.search(prefix + "TROCA", null, Pagination.firstPage());

		assertThat(page.items()).extracting(RepairJob::getName)
			.containsExactly(prefix + "Troca de filtro", prefix + "troca de pastilhas");
		assertThat(page.totalItems()).isEqualTo(2);
	}

	@Test
	void shouldSearchBySituation() {
		repository.save(repairJob("Alinhamento"));
		repository.save(new RepairJob(UUID.randomUUID(), prefix + "Balanceamento", null, PRICE, false, null));

		assertThat(repository.search(prefix, true, Pagination.firstPage()).items()).extracting(RepairJob::getName)
			.containsExactly(prefix + "Alinhamento");
		Page<RepairJob> inactive = repository.search(prefix, false, Pagination.firstPage());
		assertThat(inactive.items()).extracting(RepairJob::getName).containsExactly(prefix + "Balanceamento");
		assertThat(inactive.totalItems()).isEqualTo(1);
		assertThat(repository.search(prefix, null, Pagination.firstPage()).totalItems()).isEqualTo(2);
	}

	@Test
	void shouldPaginateKeepingTheTotal() {
		for (String name : new String[] { "A", "B", "C", "D", "E" }) {
			repository.save(repairJob(name));
		}

		Page<RepairJob> secondPage = repository.search(prefix, null, new Pagination(1, 2));
		Page<RepairJob> beyondTheEnd = repository.search(prefix, null, new Pagination(5, 2));

		assertThat(secondPage.items()).extracting(RepairJob::getName).containsExactly(prefix + "C", prefix + "D");
		assertThat(secondPage.totalItems()).isEqualTo(5);
		assertThat(secondPage.totalPages()).isEqualTo(3);
		assertThat(beyondTheEnd.items()).isEmpty();
		assertThat(beyondTheEnd.totalItems()).isEqualTo(5);
	}

	@Test
	void shouldTreatLikeWildcardsAsLiteralText() {
		repository.save(repairJob("Revisão 100%"));
		repository.save(repairJob("Revisão 1000 km"));
		repository.save(repairJob("Troca_A"));
		repository.save(repairJob("TrocaXA"));

		assertThat(repository.search(prefix + "Revisão 100%", null, Pagination.firstPage()).items())
			.extracting(RepairJob::getName)
			.containsExactly(prefix + "Revisão 100%");
		assertThat(repository.search(prefix + "Troca_", null, Pagination.firstPage()).items())
			.extracting(RepairJob::getName)
			.containsExactly(prefix + "Troca_A");
	}

	private RepairJob repairJob(String name) {
		return RepairJob.register(prefix + name, null, PRICE);
	}

}
