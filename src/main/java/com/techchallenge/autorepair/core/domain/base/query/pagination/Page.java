package com.techchallenge.autorepair.core.domain.base.query.pagination;

import java.util.List;
import java.util.function.Function;

import com.techchallenge.autorepair.core.domain.exceptions.DomainException;

/**
 * Uma página do resultado de uma listagem (ADR-0018): os itens da página, a página
 * pedida e o total de itens de todas as páginas. A lista é imutável.
 */
public record Page<T>(List<T> items, Pagination pagination, long totalItems) {

	public Page {
		if (items == null) {
			throw new DomainException("Os itens da página são obrigatórios.");
		}
		if (pagination == null) {
			throw new DomainException("A paginação é obrigatória.");
		}
		if (totalItems < 0) {
			throw new DomainException("O total de itens não pode ser negativo.");
		}
		if (items.size() > pagination.size()) {
			throw new DomainException("A página não pode ter mais itens que o tamanho pedido.");
		}
		items = List.copyOf(items);
	}

	public int totalPages() {
		return (int) ((totalItems + pagination.size() - 1) / pagination.size());
	}

	public <R> Page<R> map(Function<T, R> mapper) {
		return new Page<>(items.stream().map(mapper).toList(), pagination, totalItems);
	}

}
