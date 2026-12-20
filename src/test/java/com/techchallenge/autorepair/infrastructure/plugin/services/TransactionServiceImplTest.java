package com.techchallenge.autorepair.infrastructure.plugin.services;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.techchallenge.autorepair.core.domain.exceptions.DomainException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionStatus;
import org.springframework.transaction.support.TransactionTemplate;

/** O trabalho do core roda numa transação: confirmada no sucesso, desfeita na exceção. */
@ExtendWith(MockitoExtension.class)
class TransactionServiceImplTest {

	@Mock
	private PlatformTransactionManager transactionManager;

	@Mock
	private TransactionStatus status;

	private TransactionServiceImpl service;

	@BeforeEach
	void setUp() {
		when(transactionManager.getTransaction(any())).thenReturn(status);
		service = new TransactionServiceImpl(new TransactionTemplate(transactionManager));
	}

	@Test
	void shouldCommitAndReturnTheResultOfTheWork() {
		assertThat(service.inTransaction(() -> "feito")).isEqualTo("feito");

		verify(transactionManager).commit(status);
		verify(transactionManager, never()).rollback(any());
	}

	@Test
	void shouldRollBackAndRethrowWhenTheWorkFails() {
		DomainException failure = new DomainException("Falhou.");

		assertThatThrownBy(() -> service.inTransaction(() -> {
			throw failure;
		})).isSameAs(failure);

		verify(transactionManager).rollback(status);
		verify(transactionManager, never()).commit(any());
	}

}
