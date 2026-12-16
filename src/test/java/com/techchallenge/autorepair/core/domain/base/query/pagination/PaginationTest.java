package com.techchallenge.autorepair.core.domain.base.query.pagination;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.techchallenge.autorepair.core.domain.exceptions.DomainException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class PaginationTest {

	@Test
	void shouldStartAtTheFirstPageWithTheDefaultSize() {
		assertThat(Pagination.firstPage()).isEqualTo(new Pagination(0, Pagination.DEFAULT_SIZE));
	}

	@Test
	void shouldComputeTheOffset() {
		assertThat(new Pagination(3, 20).offset()).isEqualTo(60);
		assertThat(new Pagination(Integer.MAX_VALUE, 100).offset()).isEqualTo(214_748_364_700L);
	}

	@Test
	void shouldNotAcceptNegativePage() {
		assertThatThrownBy(() -> new Pagination(-1, 20)).isInstanceOf(DomainException.class)
			.hasMessage("O número da página não pode ser negativo.");
	}

	@ParameterizedTest
	@ValueSource(ints = { 0, 101 })
	void shouldNotAcceptSizeOutOfRange(int size) {
		assertThatThrownBy(() -> new Pagination(0, size)).isInstanceOf(DomainException.class)
			.hasMessage("O tamanho da página deve estar entre 1 e 100.");
	}

	@ParameterizedTest
	@ValueSource(ints = { 1, 100 })
	void shouldAcceptSizeAtTheLimits(int size) {
		assertThat(new Pagination(0, size).size()).isEqualTo(size);
	}

}
