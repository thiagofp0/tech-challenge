package com.techchallenge.autorepair.core.domain.valueobjects;

import java.util.Locale;

import com.techchallenge.autorepair.core.domain.exceptions.DomainException;

/**
 * E-mail do cliente, para onde vão o orçamento e o aviso de serviço finalizado.
 * <p>
 * Guardado sem espaços nas pontas e com o domínio em minúsculas (a parte antes do
 * {@code @} fica como foi informada). Aceita o formato {@code nome@dominio.tld}, com até
 * {@value #MAX_LENGTH} caracteres. A verificação é só de formato: se a caixa existe,
 * só o envio diz.
 */
public record Email(String value) {

	public static final int MAX_LENGTH = 254;

	private static final String LOCAL_PART = "[A-Za-z0-9!#$%&'*+/=?^_`{|}~-]+(\\.[A-Za-z0-9!#$%&'*+/=?^_`{|}~-]+)*";
	private static final String DOMAIN_LABEL = "[A-Za-z0-9]([A-Za-z0-9-]*[A-Za-z0-9])?";
	private static final String FORMAT = LOCAL_PART + "@" + DOMAIN_LABEL + "(\\." + DOMAIN_LABEL + ")*\\.[A-Za-z]{2,}";

	public Email {
		if (value == null || value.isBlank()) {
			throw new DomainException("O e-mail é obrigatório.");
		}
		value = value.strip();
		if (value.length() > MAX_LENGTH) {
			throw new DomainException("O e-mail deve ter no máximo " + MAX_LENGTH + " caracteres.");
		}
		if (!value.matches(FORMAT)) {
			throw new DomainException("E-mail inválido.");
		}
		int at = value.lastIndexOf('@');
		value = value.substring(0, at) + value.substring(at).toLowerCase(Locale.ROOT);
	}

	public static Email of(String value) {
		return new Email(value);
	}

}
