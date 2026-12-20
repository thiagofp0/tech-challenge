package com.techchallenge.autorepair.core.domain.entities;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import com.techchallenge.autorepair.core.domain.exceptions.DomainException;
import com.techchallenge.autorepair.core.domain.valueobjects.Money;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

class ServiceOrderRepairJobTest {

	private static final UUID ID = UUID.randomUUID();
	private static final UUID REPAIR_JOB_ID = UUID.randomUUID();
	private static final Money PRICE = Money.of(new BigDecimal("80.00"));
	private static final Instant ADDED_AT = Instant.parse("2026-12-19T11:00:00Z");

	@Test
	void shouldKeepTheCatalogCopyAndWhetherTheCustomerRequestedIt() {
		ServiceOrderRepairJob job = new ServiceOrderRepairJob(ID, REPAIR_JOB_ID, "  Alinhamento  ", PRICE, 2, false,
				ADDED_AT);

		assertThat(job.getId()).isEqualTo(ID);
		assertThat(job.getRepairJobId()).isEqualTo(REPAIR_JOB_ID);
		assertThat(job.getName()).isEqualTo("Alinhamento");
		assertThat(job.getUnitPrice()).isEqualTo(PRICE);
		assertThat(job.getQuantity()).isEqualTo(2);
		assertThat(job.isRequestedByCustomer()).isFalse();
		assertThat(job.getAddedAt()).isEqualTo(ADDED_AT);
	}

	@Test
	void shouldPriceTheServiceByItsQuantity() {
		assertThat(job("Alinhamento", 3).getTotalPrice()).isEqualTo(Money.of(new BigDecimal("240")));
	}

	@Test
	void shouldBeEqualById() {
		assertThat(job("Alinhamento", 1)).isEqualTo(job("Balanceamento", 2)).hasSameHashCodeAs(job("Outro", 1));
	}

	@ParameterizedTest
	@NullAndEmptySource
	@ValueSource(strings = "   ")
	void shouldNotExistWithoutName(String name) {
		assertThatThrownBy(() -> job(name, 1)).isInstanceOf(DomainException.class)
			.hasMessage("O nome do serviço na OS é obrigatório.");
	}

	@Test
	void shouldNotHaveANameLongerThanTheCatalog() {
		assertThat(job("a".repeat(RepairJob.NAME_MAX_LENGTH), 1).getName()).hasSize(RepairJob.NAME_MAX_LENGTH);
		assertThatThrownBy(() -> job("a".repeat(RepairJob.NAME_MAX_LENGTH + 1), 1)).isInstanceOf(DomainException.class)
			.hasMessage("O nome do serviço na OS deve ter no máximo 120 caracteres.");
	}

	@ParameterizedTest
	@ValueSource(ints = { 0, -1 })
	void shouldNotHaveAQuantityBelowOne(int quantity) {
		assertThatThrownBy(() -> job("Alinhamento", quantity)).isInstanceOf(DomainException.class)
			.hasMessage("A quantidade do serviço na OS deve ser maior que zero.");
	}

	@Test
	void shouldNotExistWithoutRequiredData() {
		assertThatThrownBy(() -> new ServiceOrderRepairJob(null, REPAIR_JOB_ID, "A", PRICE, 1, true, ADDED_AT))
			.isInstanceOf(DomainException.class)
			.hasMessage("O identificador do serviço na OS é obrigatório.");
		assertThatThrownBy(() -> new ServiceOrderRepairJob(ID, null, "A", PRICE, 1, true, ADDED_AT))
			.isInstanceOf(DomainException.class)
			.hasMessage("O serviço do catálogo incluído na OS é obrigatório.");
		assertThatThrownBy(() -> new ServiceOrderRepairJob(ID, REPAIR_JOB_ID, "A", null, 1, true, ADDED_AT))
			.isInstanceOf(DomainException.class)
			.hasMessage("O preço do serviço na OS é obrigatório.");
		assertThatThrownBy(() -> new ServiceOrderRepairJob(ID, REPAIR_JOB_ID, "A", PRICE, 1, true, null))
			.isInstanceOf(DomainException.class)
			.hasMessage("A data de inclusão do serviço na OS é obrigatória.");
	}

	private static ServiceOrderRepairJob job(String name, int quantity) {
		return new ServiceOrderRepairJob(ID, REPAIR_JOB_ID, name, PRICE, quantity, true, ADDED_AT);
	}

}
