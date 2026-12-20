package com.techchallenge.autorepair.core.services;

import java.util.function.Supplier;

/**
 * Delimita uma transação a partir do core (ADR-0024). Uma Application usa este serviço
 * quando um comando de negócio precisa gravar mais de um agregado de forma atômica (ex.:
 * a peça na OS e a reserva no estoque): ou todas as gravações valem, ou nenhuma. Na
 * maioria dos comandos basta um agregado por transação, e o repositório já cuida disso.
 * <p>
 * A implementação fica em {@code infrastructure}, sem que o core dependa do Spring.
 */
public interface TransactionService {

	/**
	 * Executa {@code work} numa transação e devolve o resultado. Se {@code work} lançar
	 * uma exceção, a transação é desfeita e a exceção chega a quem chamou.
	 */
	<T> T inTransaction(Supplier<T> work);

}
