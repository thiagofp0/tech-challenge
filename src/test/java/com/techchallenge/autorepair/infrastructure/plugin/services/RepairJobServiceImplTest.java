package com.techchallenge.autorepair.infrastructure.plugin.services;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.techchallenge.autorepair.core.domain.base.query.pagination.Page;
import com.techchallenge.autorepair.core.domain.base.query.pagination.Pagination;
import com.techchallenge.autorepair.core.domain.entities.RepairJob;
import com.techchallenge.autorepair.core.domain.valueobjects.Money;
import com.techchallenge.autorepair.core.repositories.RepairJobRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/** As operações técnicas do catálogo de serviços vão ao repositório do agregado. */
@ExtendWith(MockitoExtension.class)
class RepairJobServiceImplTest {

	private static final RepairJob REPAIR_JOB = RepairJob.register("Troca de óleo", null, Money.of(BigDecimal.TEN));

	@Mock
	private RepairJobRepository repository;

	@InjectMocks
	private RepairJobServiceImpl service;

	@Test
	void shouldFindTheRepairJobAndTheIdByName() {
		when(repository.findById(REPAIR_JOB.getId())).thenReturn(Optional.of(REPAIR_JOB));
		when(repository.findIdByName("Troca de óleo")).thenReturn(Optional.of(REPAIR_JOB.getId()));

		assertThat(service.findRepairJob(REPAIR_JOB.getId())).contains(REPAIR_JOB);
		assertThat(service.findRepairJobIdByName("Troca de óleo")).contains(REPAIR_JOB.getId());
	}

	@Test
	void shouldTellWhetherTheRepairJobIsInAnyServiceOrder() {
		UUID id = UUID.randomUUID();
		when(repository.isUsedInAnyServiceOrder(id)).thenReturn(true);

		assertThat(service.isUsedInAnyServiceOrder(id)).isTrue();
	}

	@Test
	void shouldSaveAndDelete() {
		when(repository.save(REPAIR_JOB)).thenReturn(REPAIR_JOB);

		assertThat(service.save(REPAIR_JOB)).isSameAs(REPAIR_JOB);
		service.delete(REPAIR_JOB);

		verify(repository).delete(REPAIR_JOB);
	}

	@Test
	void shouldSearch() {
		Page<RepairJob> page = new Page<>(List.of(REPAIR_JOB), Pagination.firstPage(), 1);
		when(repository.search("óleo", true, Pagination.firstPage())).thenReturn(page);

		assertThat(service.search("óleo", true, Pagination.firstPage())).isSameAs(page);
	}

}
