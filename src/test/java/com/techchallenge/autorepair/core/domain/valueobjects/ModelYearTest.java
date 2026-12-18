package com.techchallenge.autorepair.core.domain.valueobjects;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Year;

import com.techchallenge.autorepair.core.domain.exceptions.DomainException;
import org.junit.jupiter.api.Test;

class ModelYearTest {

	private static final int NEXT_YEAR = Year.now().getValue() + 1;

	@Test
	void shouldAcceptFrom1900ToNextYear() {
		assertThat(ModelYear.of(1900).value()).isEqualTo(1900);
		assertThat(ModelYear.of(2022).value()).isEqualTo(2022);
		assertThat(ModelYear.of(NEXT_YEAR).value()).isEqualTo(NEXT_YEAR);
	}

	@Test
	void shouldRejectAYearBefore1900() {
		assertThatThrownBy(() -> ModelYear.of(1899))
			.isInstanceOf(DomainException.class)
			.hasMessage("Ano do modelo inválido: informe um ano entre 1900 e " + NEXT_YEAR + ".");
	}

	@Test
	void shouldRejectAYearAfterTheNextOne() {
		assertThatThrownBy(() -> new ModelYear(NEXT_YEAR + 1))
			.isInstanceOf(DomainException.class)
			.hasMessage("Ano do modelo inválido: informe um ano entre 1900 e " + NEXT_YEAR + ".");
	}

	@Test
	void shouldRequireTheYear() {
		assertThatThrownBy(() -> ModelYear.of(null))
			.isInstanceOf(DomainException.class)
			.hasMessage("O ano do modelo é obrigatório.");
	}

	@Test
	void shouldBeEqualByValue() {
		assertThat(ModelYear.of(2022)).isEqualTo(new ModelYear(2022)).hasSameHashCodeAs(new ModelYear(2022));
		assertThat(ModelYear.of(2022)).isNotEqualTo(ModelYear.of(2023));
	}

}
