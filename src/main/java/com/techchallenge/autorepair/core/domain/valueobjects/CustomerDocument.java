package com.techchallenge.autorepair.core.domain.valueobjects;

import com.techchallenge.autorepair.core.domain.enums.DocumentType;
import com.techchallenge.autorepair.core.domain.exceptions.DomainException;

/**
 * Documento que identifica o cliente: CPF (pessoa física) ou CNPJ (pessoa jurídica).
 * <p>
 * O número é guardado sem pontos, barra, traço ou espaços e em maiúsculas. Na
 * construção são conferidos o tamanho e os dígitos verificadores. O CNPJ aceita o
 * formato alfanumérico (vigente a partir de 2026): 12 caracteres {@code [0-9A-Z]}
 * seguidos de 2 dígitos verificadores numéricos.
 */
public record CustomerDocument(DocumentType type, String number) {

	private static final int CPF_LENGTH = 11;
	private static final int CNPJ_LENGTH = 14;
	private static final int[] CNPJ_FIRST_WEIGHTS = { 5, 4, 3, 2, 9, 8, 7, 6, 5, 4, 3, 2 };
	private static final int[] CNPJ_SECOND_WEIGHTS = { 6, 5, 4, 3, 2, 9, 8, 7, 6, 5, 4, 3, 2 };

	public CustomerDocument {
		if (type == null) {
			throw new DomainException("O tipo do documento é obrigatório.");
		}
		if (number == null || number.isBlank()) {
			throw new DomainException("O número do documento é obrigatório.");
		}
		number = normalize(number);
		boolean valid = switch (type) {
			case CPF -> isValidCpf(number);
			case CNPJ -> isValidCnpj(number);
		};
		if (!valid) {
			throw new DomainException(type + " inválido.");
		}
	}

	public static CustomerDocument of(DocumentType type, String number) {
		return new CustomerDocument(type, number);
	}

	private static String normalize(String number) {
		return number.replaceAll("[.\\-/\\s]", "").toUpperCase();
	}

	private static boolean isValidCpf(String number) {
		if (!number.matches("\\d{" + CPF_LENGTH + "}") || hasAllCharactersEqual(number)) {
			return false;
		}
		int firstDigit = cpfCheckDigit(number, 9);
		int secondDigit = cpfCheckDigit(number, 10);
		return firstDigit == digitAt(number, 9) && secondDigit == digitAt(number, 10);
	}

	private static int cpfCheckDigit(String number, int length) {
		int sum = 0;
		for (int i = 0; i < length; i++) {
			sum += digitAt(number, i) * (length + 1 - i);
		}
		return checkDigitFromSum(sum);
	}

	private static boolean isValidCnpj(String number) {
		if (!number.matches("[0-9A-Z]{12}\\d{2}") || hasAllCharactersEqual(number)) {
			return false;
		}
		int firstDigit = cnpjCheckDigit(number, CNPJ_FIRST_WEIGHTS);
		int secondDigit = cnpjCheckDigit(number, CNPJ_SECOND_WEIGHTS);
		return firstDigit == digitAt(number, CNPJ_LENGTH - 2) && secondDigit == digitAt(number, CNPJ_LENGTH - 1);
	}

	/**
	 * Cada caractere vale o seu código ASCII menos 48: dígitos valem 0 a 9 e letras
	 * de A (17) a Z (42), como define a Receita Federal para o CNPJ alfanumérico.
	 */
	private static int cnpjCheckDigit(String number, int[] weights) {
		int sum = 0;
		for (int i = 0; i < weights.length; i++) {
			sum += (number.charAt(i) - '0') * weights[i];
		}
		return checkDigitFromSum(sum);
	}

	private static int checkDigitFromSum(int sum) {
		int remainder = sum % 11;
		return remainder < 2 ? 0 : 11 - remainder;
	}

	private static int digitAt(String number, int index) {
		return number.charAt(index) - '0';
	}

	private static boolean hasAllCharactersEqual(String number) {
		return number.chars().distinct().count() == 1;
	}

}
