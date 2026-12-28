package com.techchallenge.autorepair.infrastructure.plugin.repositories;

import lombok.AccessLevel;
import lombok.NoArgsConstructor;

/**
 * Monta os padrões de {@code LIKE} das listagens filtradas por trecho de texto. O trecho
 * pesquisado é literal: {@code %}, {@code _} e {@code \} são escapados por {@code \}, que
 * os SQL declaram com {@code ESCAPE '\'}.
 */
@NoArgsConstructor(access = AccessLevel.PRIVATE)
final class LikePatterns {

	/** Padrão que encontra o trecho em qualquer posição, ou nulo (sem filtro) se não houver trecho. */
	static String contains(String text) {
		return text == null ? null : "%" + escape(text) + "%";
	}

	private static String escape(String text) {
		return text.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
	}

}
