package com.techchallenge.autorepair.core.domain.valueobjects;

import com.techchallenge.autorepair.core.domain.exceptions.DomainException;

/**
 * Placa do veículo, guardada em maiúsculas e sem hífen ou espaços.
 * <p>
 * Aceita o padrão antigo ({@code ABC1234}) e o Mercosul ({@code ABC1D23}): três
 * letras, um dígito, uma letra ou dígito e dois dígitos.
 */
public record LicensePlate(String value) {

	private static final String FORMAT = "[A-Z]{3}[0-9][A-Z0-9][0-9]{2}";

	public LicensePlate {
		if (value == null || value.isBlank()) {
			throw new DomainException("A placa do veículo é obrigatória.");
		}
		value = value.replaceAll("[\\-\\s]", "").toUpperCase();
		if (!value.matches(FORMAT)) {
			throw new DomainException("Placa inválida: use o padrão ABC1234 ou o Mercosul ABC1D23.");
		}
	}

	public static LicensePlate of(String value) {
		return new LicensePlate(value);
	}

}
