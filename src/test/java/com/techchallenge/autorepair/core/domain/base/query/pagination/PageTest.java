package com.techchallenge.autorepair.core.domain.base.query.pagination;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.List;

import com.techchallenge.autorepair.core.domain.exceptions.DomainException;
import org.junit.jupiter.api.Test;

class PageTest {

	private static final Pagination TWO_PER_PAGE = new Pagination(0, 2);

	@Test
	void shouldComputeTotalPages() {
		assertThat(new Page<>(List.of(), TWO_PER_PAGE, 0).totalPages()).isZero();
		assertThat(new Page<>(List.of("a", "b"), TWO_PER_PAGE, 4).totalPages()).isEqualTo(2);
		assertThat(new Page<>(List.of("a", "b"), TWO_PER_PAGE, 5).totalPages()).isEqualTo(3);
	}

	@Test
	void shouldKeepAnImmutableCopyOfTheItems() {
		List<String> items = new ArrayList<>(List.of("a"));
		Page<String> page = new Page<>(items, TWO_PER_PAGE, 1);
		items.add("b");

		assertThat(page.items()).containsExactly("a");
		assertThatThrownBy(() -> page.items().add("c")).isInstanceOf(UnsupportedOperationException.class);
	}

	@Test
	void shouldMapTheItemsKeepingThePagination() {
		Page<Integer> page = new Page<>(List.of("a", "bb"), TWO_PER_PAGE, 7).map(String::length);

		assertThat(page.items()).containsExactly(1, 2);
		assertThat(page.pagination()).isEqualTo(TWO_PER_PAGE);
		assertThat(page.totalItems()).isEqualTo(7);
	}

	@Test
	void shouldNotAcceptInvalidPages() {
		assertThatThrownBy(() -> new Page<>(null, TWO_PER_PAGE, 0)).isInstanceOf(DomainException.class)
			.hasMessage("Os itens da página são obrigatórios.");
		assertThatThrownBy(() -> new Page<>(List.of(), null, 0)).isInstanceOf(DomainException.class)
			.hasMessage("A paginação é obrigatória.");
		assertThatThrownBy(() -> new Page<>(List.of(), TWO_PER_PAGE, -1)).isInstanceOf(DomainException.class)
			.hasMessage("O total de itens não pode ser negativo.");
		assertThatThrownBy(() -> new Page<>(List.of("a", "b", "c"), TWO_PER_PAGE, 3))
			.isInstanceOf(DomainException.class)
			.hasMessage("A página não pode ter mais itens que o tamanho pedido.");
	}

}
