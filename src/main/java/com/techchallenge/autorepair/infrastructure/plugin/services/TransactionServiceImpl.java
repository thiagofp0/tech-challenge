package com.techchallenge.autorepair.infrastructure.plugin.services;

import java.util.function.Supplier;

import com.techchallenge.autorepair.core.services.TransactionService;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Transações do core com o {@link TransactionTemplate} do Spring (ADR-0024). As gravações
 * dos repositórios feitas dentro de {@link #inTransaction} entram na mesma transação (os
 * {@code @Transactional} deles participam da transação já aberta). Uma exceção desfaz
 * tudo e é relançada sem alteração, então o {@code GlobalExceptionHandler} a trata como
 * de costume.
 */
@Component
public class TransactionServiceImpl implements TransactionService {

	private final TransactionTemplate transactionTemplate;

	public TransactionServiceImpl(TransactionTemplate transactionTemplate) {
		this.transactionTemplate = transactionTemplate;
	}

	@Override
	public <T> T inTransaction(Supplier<T> work) {
		return transactionTemplate.execute(status -> work.get());
	}

}
