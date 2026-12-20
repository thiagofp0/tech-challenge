package com.techchallenge.autorepair.infrastructure.mappers;

import java.util.function.Function;

import com.techchallenge.autorepair.core.domain.base.query.pagination.Page;
import com.techchallenge.autorepair.infrastructure.dto.api.responsemodel.PageResponseModel;

/** Converte uma {@link Page} do core no corpo de resposta das listagens (ADR-0018). */
public final class PageMapper {

	private PageMapper() {
	}

	public static <T, R> PageResponseModel<R> toResponse(Page<T> page, Function<T, R> itemMapper) {
		return new PageResponseModel<>(page.items().stream().map(itemMapper).toList(), page.pagination().page(),
				page.pagination().size(), page.totalItems(), page.totalPages());
	}

}
