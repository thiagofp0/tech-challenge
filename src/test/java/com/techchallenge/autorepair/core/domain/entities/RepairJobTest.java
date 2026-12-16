package com.techchallenge.autorepair.core.domain.entities;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.util.UUID;

import com.techchallenge.autorepair.core.domain.exceptions.DomainException;
import com.techchallenge.autorepair.core.domain.valueobjects.Money;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

class RepairJobTest {

	private static final Money PRICE = Money.of(new BigDecimal("150.00"));

	@Test
	void shouldRegisterAsActiveAndWithoutVersion() {
		RepairJob repairJob = RepairJob.register("  Troca de óleo  ", "  Inclui a mão de obra  ", PRICE);

		assertThat(repairJob.getId()).isNotNull();
		assertThat(repairJob.getName()).isEqualTo("Troca de óleo");
		assertThat(repairJob.getDescription()).isEqualTo("Inclui a mão de obra");
		assertThat(repairJob.getPrice()).isEqualTo(PRICE);
		assertThat(repairJob.isActive()).isTrue();
		assertThat(repairJob.getVersion()).isNull();
	}

	@Test
	void shouldRegisterEachServiceWithItsOwnId() {
		assertThat(RepairJob.register("Alinhamento", null, PRICE).getId())
			.isNotEqualTo(RepairJob.register("Alinhamento", null, PRICE).getId());
	}

	@Test
	void shouldBeRebuiltInactiveWithItsVersion() {
		UUID id = UUID.randomUUID();

		RepairJob repairJob = new RepairJob(id, "Balanceamento", null, PRICE, false, 3L);

		assertThat(repairJob.getId()).isEqualTo(id);
		assertThat(repairJob.isActive()).isFalse();
		assertThat(repairJob.getVersion()).isEqualTo(3L);
	}

	@ParameterizedTest
	@NullAndEmptySource
	@ValueSource(strings = "   ")
	void shouldTreatBlankDescriptionAsAbsent(String description) {
		assertThat(RepairJob.register("Alinhamento", description, PRICE).getDescription()).isNull();
	}

	@ParameterizedTest
	@NullAndEmptySource
	@ValueSource(strings = "   ")
	void shouldNotExistWithoutName(String name) {
		assertThatThrownBy(() -> RepairJob.register(name, null, PRICE)).isInstanceOf(DomainException.class)
			.hasMessage("O nome do serviço é obrigatório.");
	}

	@Test
	void shouldNotExistWithNameLongerThanTheLimit() {
		assertThat(RepairJob.register("a".repeat(120), null, PRICE).getName()).hasSize(120);
		assertThatThrownBy(() -> RepairJob.register("a".repeat(121), null, PRICE))
			.isInstanceOf(DomainException.class)
			.hasMessage("O nome do serviço deve ter no máximo 120 caracteres.");
	}

	@Test
	void shouldNotExistWithoutPrice() {
		assertThatThrownBy(() -> RepairJob.register("Alinhamento", null, null)).isInstanceOf(DomainException.class)
			.hasMessage("O preço do serviço é obrigatório.");
	}

	@Test
	void shouldNotExistWithoutId() {
		assertThatThrownBy(() -> new RepairJob(null, "Alinhamento", null, PRICE, true, null))
			.isInstanceOf(DomainException.class)
			.hasMessage("O identificador do serviço é obrigatório.");
	}

	@Test
	void shouldBeEqualByIdOnly() {
		UUID id = UUID.randomUUID();

		assertThat(new RepairJob(id, "Alinhamento", null, PRICE, true, 0L))
			.isEqualTo(new RepairJob(id, "Outro nome", "x", Money.of(BigDecimal.ONE), false, 5L))
			.isNotEqualTo(RepairJob.register("Alinhamento", null, PRICE));
	}

}
