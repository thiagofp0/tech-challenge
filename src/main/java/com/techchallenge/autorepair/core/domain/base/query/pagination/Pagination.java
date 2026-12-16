package com.techchallenge.autorepair.core.domain.base.query.pagination;

import com.techchallenge.autorepair.core.domain.exceptions.DomainException;

/**
 * Página pedida numa listagem (ADR-0018): o número da página, a partir de 0, e quantos
 * itens ela traz, entre 1 e {@value #MAX_SIZE}.
 */
public record Pagination(int page, int size) {

	public static final int DEFAULT_SIZE = 20;
	public static final int MAX_SIZE = 100;

	public Pagination {
		if (page < 0) {
			throw new DomainException("O número da página não pode ser negativo.");
		}
		if (size < 1 || size > MAX_SIZE) {
			throw new DomainException("O tamanho da página deve estar entre 1 e " + MAX_SIZE + ".");
		}
	}

	public static Pagination firstPage() {
		return new Pagination(0, DEFAULT_SIZE);
	}

	/** Quantos itens pular para chegar a esta página. */
	public long offset() {
		return (long) page * size;
	}

}
