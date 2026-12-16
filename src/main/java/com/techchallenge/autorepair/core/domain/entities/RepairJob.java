package com.techchallenge.autorepair.core.domain.entities;

import java.util.UUID;

import com.techchallenge.autorepair.core.domain.exceptions.DomainException;
import com.techchallenge.autorepair.core.domain.valueobjects.Money;
import lombok.EqualsAndHashCode;
import lombok.Getter;

/**
 * Serviço do catálogo, raiz do agregado {@code RepairJob}: um trabalho que a oficina
 * oferece (ex.: "Troca de óleo"), com o preço de tabela atual. É adicionado às OS como
 * serviço solicitado ou não solicitado; a OS guarda só o id dele e copia o nome e o
 * preço daquele momento (docs/modelo-de-dados.md).
 * <p>
 * Um serviço <b>inativo</b> continua nas OS que já o têm, mas não pode entrar em novas
 * OS. É o que acontece quando se exclui um serviço que já foi usado em alguma OS.
 * <p>
 * Imutável e sem operações (ADR-0019): o construtor garante que toda instância é válida
 * (nome obrigatório com até {@value #NAME_MAX_LENGTH} caracteres e preço informado). As
 * regras de transição (edição, exclusão ou inativação, reativação) ficam na
 * {@code RepairJobApplication}, que cria uma nova instância com o estado resultante.
 * <p>
 * {@code version} é o controle de concorrência do agregado (lock otimista): nulo num
 * serviço recém-cadastrado, preenchido quando o serviço vem do armazenamento.
 */
@Getter
@EqualsAndHashCode(onlyExplicitlyIncluded = true)
public class RepairJob {

	public static final int NAME_MAX_LENGTH = 120;

	@EqualsAndHashCode.Include
	private final UUID id;
	private final String name;
	private final String description;
	private final Money price;
	private final boolean active;
	private final Long version;

	public RepairJob(UUID id, String name, String description, Money price, boolean active, Long version) {
		if (id == null) {
			throw new DomainException("O identificador do serviço é obrigatório.");
		}
		this.id = id;
		this.name = requireName(name);
		this.description = description == null || description.isBlank() ? null : description.strip();
		if (price == null) {
			throw new DomainException("O preço do serviço é obrigatório.");
		}
		this.price = price;
		this.active = active;
		this.version = version;
	}

	/**
	 * Estado inicial de um serviço no comando "Cadastra serviço no catálogo": id novo,
	 * ativo e ainda sem versão.
	 */
	public static RepairJob register(String name, String description, Money price) {
		return new RepairJob(UUID.randomUUID(), name, description, price, true, null);
	}

	private static String requireName(String name) {
		String trimmed = name == null ? "" : name.strip();
		if (trimmed.isEmpty()) {
			throw new DomainException("O nome do serviço é obrigatório.");
		}
		if (trimmed.length() > NAME_MAX_LENGTH) {
			throw new DomainException("O nome do serviço deve ter no máximo " + NAME_MAX_LENGTH + " caracteres.");
		}
		return trimmed;
	}

}
