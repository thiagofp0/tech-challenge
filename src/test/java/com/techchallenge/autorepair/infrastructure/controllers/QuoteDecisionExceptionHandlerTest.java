package com.techchallenge.autorepair.infrastructure.controllers;

import static org.assertj.core.api.Assertions.assertThat;

import com.techchallenge.autorepair.core.domain.exceptions.DomainException;
import com.techchallenge.autorepair.core.domain.exceptions.NotFoundException;
import org.junit.jupiter.api.Test;
import org.springframework.dao.CannotAcquireLockException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.web.servlet.ModelAndView;

/** Erros das páginas de decisão do orçamento viram a página de erro, com o status da API (ADR-0011). */
class QuoteDecisionExceptionHandlerTest {

	private final QuoteDecisionExceptionHandler handler = new QuoteDecisionExceptionHandler();

	@Test
	void shouldShowTheMessageOfAMissingResourceAsNotFound() {
		expectErrorPage(handler.handleNotFound(new NotFoundException("Link de decisão inválido.")),
				HttpStatus.NOT_FOUND, "Link de decisão inválido.");
	}

	@Test
	void shouldShowTheMessageOfABusinessRuleAsUnprocessable() {
		expectErrorPage(handler.handleDomain(new DomainException("O orçamento desta OS já foi aprovado.")),
				HttpStatus.UNPROCESSABLE_CONTENT, "O orçamento desta OS já foi aprovado.");
	}

	@Test
	void shouldAskToOpenTheLinkAgainWhenTheOrderChangedAtTheSameTime() {
		expectErrorPage(handler.handleConflict(new OptimisticLockingFailureException("versão")), HttpStatus.CONFLICT,
				QuoteDecisionExceptionHandler.CONFLICT_MESSAGE);
	}

	@Test
	void shouldAskToOpenTheLinkAgainWhenTheDatabaseCancelsTheDecisionBecauseOfADeadlock() {
		expectErrorPage(handler.handleConflict(new CannotAcquireLockException("deadlock detected")),
				HttpStatus.CONFLICT, QuoteDecisionExceptionHandler.CONFLICT_MESSAGE);
	}

	@Test
	void shouldHideTheDetailsOfAnUnexpectedError() {
		expectErrorPage(handler.handleUnexpected(new IllegalStateException("detalhe interno")),
				HttpStatus.INTERNAL_SERVER_ERROR, QuoteDecisionExceptionHandler.UNEXPECTED_MESSAGE);
	}

	private static void expectErrorPage(ModelAndView page, HttpStatus status, String message) {
		assertThat(page.getViewName()).isEqualTo(QuoteDecisionExceptionHandler.ERROR_VIEW);
		assertThat(page.getStatus()).isEqualTo(status);
		assertThat(page.getModel()).containsEntry("message", message);
	}

}
