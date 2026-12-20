package com.techchallenge.autorepair.infrastructure.plugin.services;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.util.UUID;

import com.techchallenge.autorepair.core.domain.entities.RepairJob;
import com.techchallenge.autorepair.core.domain.exceptions.DomainException;
import com.techchallenge.autorepair.core.domain.valueobjects.Money;
import com.techchallenge.autorepair.core.repositories.RepairJobRepository;
import com.techchallenge.autorepair.infrastructure.plugin.config.database.PostgresTestcontainersConfig;
import com.techchallenge.autorepair.infrastructure.plugin.repositories.JdbcRepairJobRepositoryImpl;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jdbc.test.autoconfigure.DataJdbcTest;
import org.springframework.context.annotation.Import;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Com banco real: as gravações dos repositórios feitas dentro de
 * {@link TransactionServiceImpl#inTransaction} entram na mesma transação e são desfeitas
 * juntas quando o trabalho falha. Sem a transação do teste, para cada caso ver o que de
 * fato foi confirmado.
 */
@DataJdbcTest
@Import({ PostgresTestcontainersConfig.class, JdbcRepairJobRepositoryImpl.class })
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class TransactionServiceImplIntegrationTest {

	@Autowired
	private RepairJobRepository repository;

	@Autowired
	private TransactionTemplate transactionTemplate;

	private TransactionServiceImpl transactionService() {
		return new TransactionServiceImpl(transactionTemplate);
	}

	private static RepairJob newRepairJob() {
		return RepairJob.register("Serviço " + UUID.randomUUID(), null, Money.of(BigDecimal.TEN));
	}

	@Test
	void shouldKeepEverySaveWhenTheWorkSucceeds() {
		RepairJob first = newRepairJob();
		RepairJob second = newRepairJob();

		transactionService().inTransaction(() -> {
			repository.save(first);
			return repository.save(second);
		});

		assertThat(repository.findById(first.getId())).isPresent();
		assertThat(repository.findById(second.getId())).isPresent();
	}

	@Test
	void shouldUndoEverySaveWhenTheWorkFails() {
		RepairJob first = newRepairJob();

		assertThatThrownBy(() -> transactionService().inTransaction(() -> {
			repository.save(first);
			throw new DomainException("Falhou depois da primeira gravação.");
		})).isInstanceOf(DomainException.class);

		assertThat(repository.findById(first.getId())).isEmpty();
	}

}
