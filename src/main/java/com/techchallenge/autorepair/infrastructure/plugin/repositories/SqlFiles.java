package com.techchallenge.autorepair.infrastructure.plugin.repositories;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;

import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import org.springframework.core.io.ClassPathResource;

/**
 * Lê os arquivos {@code .sql} que ficam em {@code src/main/resources}, no mesmo pacote
 * da classe que os usa, na pasta {@code sql/} (convenção do CLAUDE.md: SQL nunca fica
 * inline no Java).
 */
@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class SqlFiles {

	/**
	 * @param owner a classe que usa o SQL; o caminho é resolvido a partir do pacote dela
	 * @param path  o caminho relativo, por exemplo {@code sql/find_employee_by_username.sql}
	 */
	public static String load(Class<?> owner, String path) {
		try {
			return new ClassPathResource(path, owner).getContentAsString(StandardCharsets.UTF_8);
		}
		catch (IOException e) {
			throw new UncheckedIOException("Não foi possível ler o SQL " + path, e);
		}
	}

}
