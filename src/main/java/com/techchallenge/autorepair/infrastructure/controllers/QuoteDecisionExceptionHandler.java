package com.techchallenge.autorepair.infrastructure.controllers;

import java.util.Map;

import com.techchallenge.autorepair.core.domain.exceptions.DomainException;
import com.techchallenge.autorepair.core.domain.exceptions.NotFoundException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.dao.ConcurrencyFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.servlet.ModelAndView;

/**
 * Erros das páginas de decisão do orçamento como uma página HTML, com o mesmo status que
 * a API usaria (ADR-0011): o cliente abre o link no navegador, onde um ProblemDetail em
 * JSON não faria sentido. Vale só para o {@link QuoteDecisionController} e vem antes do
 * {@link GlobalExceptionHandler}.
 */
@Slf4j
@Order(Ordered.HIGHEST_PRECEDENCE)
@ControllerAdvice(assignableTypes = QuoteDecisionController.class)
public class QuoteDecisionExceptionHandler {

	static final String ERROR_VIEW = "quote-decision/error";
	static final String CONFLICT_MESSAGE = "O orçamento foi alterado enquanto a decisão era registrada. "
			+ "Abra o link de novo para ver a situação atual.";
	static final String UNEXPECTED_MESSAGE = "Não foi possível registrar a decisão agora. Tente de novo mais tarde.";

	@ExceptionHandler(NotFoundException.class)
	ModelAndView handleNotFound(NotFoundException ex) {
		return page(HttpStatus.NOT_FOUND, ex.getMessage());
	}

	@ExceptionHandler(DomainException.class)
	ModelAndView handleDomain(DomainException ex) {
		return page(HttpStatus.UNPROCESSABLE_CONTENT, ex.getMessage());
	}

	@ExceptionHandler(ConcurrencyFailureException.class)
	ModelAndView handleConflict(ConcurrencyFailureException ex) {
		log.warn("Conflito de concorrência na decisão do orçamento: {}", ex.getMostSpecificCause().getMessage());
		return page(HttpStatus.CONFLICT, CONFLICT_MESSAGE);
	}

	@ExceptionHandler(Exception.class)
	ModelAndView handleUnexpected(Exception ex) {
		log.error("Erro inesperado na página de decisão do orçamento", ex);
		return page(HttpStatus.INTERNAL_SERVER_ERROR, UNEXPECTED_MESSAGE);
	}

	private static ModelAndView page(HttpStatus status, String message) {
		return new ModelAndView(ERROR_VIEW, Map.of("message", message), status);
	}

}
