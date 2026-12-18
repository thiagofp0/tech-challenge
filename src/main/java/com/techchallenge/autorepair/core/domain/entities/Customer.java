package com.techchallenge.autorepair.core.domain.entities;

import java.util.UUID;

import com.techchallenge.autorepair.core.domain.exceptions.DomainException;
import com.techchallenge.autorepair.core.domain.valueobjects.CustomerDocument;
import com.techchallenge.autorepair.core.domain.valueobjects.Email;
import com.techchallenge.autorepair.core.domain.valueobjects.PhoneNumber;
import lombok.EqualsAndHashCode;
import lombok.Getter;

/**
 * Cliente, raiz do agregado {@code Customer}: pessoa física ou jurídica identificada pelo
 * documento (CPF/CNPJ), que recebe as notificações por e-mail e decide sobre o orçamento.
 * Veículos e OS apontam para ele só pelo id.
 * <p>
 * Imutável e sem operações (ADR-0019): o construtor garante que toda instância é válida
 * (nome obrigatório com até {@value #NAME_MAX_LENGTH} caracteres, documento, e-mail e
 * telefone informados; os value objects já validaram o formato de cada um). As regras que
 * dependem de outros dados (documento único, exclusão só sem OS e sem veículos) ficam na
 * {@code CustomerApplication}, que cria uma nova instância com o estado resultante.
 * <p>
 * {@code version} é o controle de concorrência do agregado (lock otimista): nulo num
 * cliente recém-cadastrado, preenchido quando o cliente vem do armazenamento.
 */
@Getter
@EqualsAndHashCode(onlyExplicitlyIncluded = true)
public class Customer {

	public static final int NAME_MAX_LENGTH = 150;

	@EqualsAndHashCode.Include
	private final UUID id;
	private final String name;
	private final CustomerDocument document;
	private final Email email;
	private final PhoneNumber phone;
	private final Long version;

	public Customer(UUID id, String name, CustomerDocument document, Email email, PhoneNumber phone, Long version) {
		if (id == null) {
			throw new DomainException("O identificador do cliente é obrigatório.");
		}
		this.id = id;
		this.name = requireName(name);
		if (document == null) {
			throw new DomainException("O documento do cliente é obrigatório.");
		}
		this.document = document;
		if (email == null) {
			throw new DomainException("O e-mail é obrigatório.");
		}
		this.email = email;
		if (phone == null) {
			throw new DomainException("O telefone é obrigatório.");
		}
		this.phone = phone;
		this.version = version;
	}

	/**
	 * Estado inicial de um cliente no comando "Finaliza cadastro do cliente": id novo e
	 * ainda sem versão.
	 */
	public static Customer register(String name, CustomerDocument document, Email email, PhoneNumber phone) {
		return new Customer(UUID.randomUUID(), name, document, email, phone, null);
	}

	private static String requireName(String name) {
		String trimmed = name == null ? "" : name.strip();
		if (trimmed.isEmpty()) {
			throw new DomainException("O nome do cliente é obrigatório.");
		}
		if (trimmed.length() > NAME_MAX_LENGTH) {
			throw new DomainException("O nome do cliente deve ter no máximo " + NAME_MAX_LENGTH + " caracteres.");
		}
		return trimmed;
	}

}
