package com.techchallenge.autorepair.infrastructure.controllers;

import java.net.URI;
import java.util.ArrayList;
import java.util.List;

import com.techchallenge.autorepair.core.domain.exceptions.DomainException;
import com.techchallenge.autorepair.core.domain.exceptions.InsufficientStockException;
import com.techchallenge.autorepair.core.domain.exceptions.InvalidCredentialsException;
import com.techchallenge.autorepair.core.domain.exceptions.InvalidServiceOrderTransitionException;
import com.techchallenge.autorepair.core.domain.exceptions.NotFoundException;
import com.techchallenge.autorepair.infrastructure.dto.api.responsemodel.FieldErrorResponseModel;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.MessageSourceResolvable;
import org.springframework.dao.ConcurrencyFailureException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.ServletWebRequest;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

/**
 * Converte as exceções lançadas pelos controllers em respostas {@link ProblemDetail}
 * (RFC 9457), no formato descrito na ADR-0011.
 * <p>
 * As exceções do Spring MVC (JSON malformado, método não suportado, parâmetro
 * ausente etc.) são tratadas pela classe base; os textos delas, em português, ficam
 * em {@code messages.properties}. Os erros 401/403 da segurança não passam por aqui:
 * ver {@code ProblemDetailSecurityHandler}.
 */
@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

	private static final String ERRORS_PROPERTY = "errors";
	private static final String CURRENT_STATUS_PROPERTY = "currentStatus";
	private static final String ATTEMPTED_ACTION_PROPERTY = "attemptedAction";
	private static final String INVENTORY_ITEM_ID_PROPERTY = "inventoryItemId";
	private static final String REQUESTED_QUANTITY_PROPERTY = "requestedQuantity";
	private static final String AVAILABLE_QUANTITY_PROPERTY = "availableQuantity";
	private static final String BUSINESS_RULE_TITLE = "Regra de negócio violada";

	@ExceptionHandler(DomainException.class)
	ResponseEntity<Object> handleDomainException(DomainException ex, WebRequest request) {
		return problem(ex, HttpStatus.UNPROCESSABLE_CONTENT, BUSINESS_RULE_TITLE, ex.getMessage(), request);
	}

	/**
	 * Transição fora da máquina de estados da OS (issue #33): o mesmo 422 das regras de
	 * negócio, com o status atual e a ação tentada em campos próprios, para o cliente da
	 * API não depender do texto do {@code detail}.
	 */
	@ExceptionHandler(InvalidServiceOrderTransitionException.class)
	ResponseEntity<Object> handleInvalidServiceOrderTransition(InvalidServiceOrderTransitionException ex,
			WebRequest request) {
		ProblemDetail body = ProblemDetail.forStatusAndDetail(HttpStatus.UNPROCESSABLE_CONTENT, ex.getMessage());
		body.setTitle(BUSINESS_RULE_TITLE);
		body.setProperty(CURRENT_STATUS_PROPERTY, ex.getCurrentStatus());
		body.setProperty(ATTEMPTED_ACTION_PROPERTY, ex.getAttemptedAction());
		return handleExceptionInternal(ex, body, new HttpHeaders(), HttpStatus.UNPROCESSABLE_CONTENT, request);
	}

	/**
	 * Falta de estoque na reserva de uma peça/insumo (issue #43): o mesmo 422 das regras
	 * de negócio, com o item, a quantidade solicitada e a disponível em campos próprios.
	 */
	@ExceptionHandler(InsufficientStockException.class)
	ResponseEntity<Object> handleInsufficientStock(InsufficientStockException ex, WebRequest request) {
		ProblemDetail body = ProblemDetail.forStatusAndDetail(HttpStatus.UNPROCESSABLE_CONTENT, ex.getMessage());
		body.setTitle(BUSINESS_RULE_TITLE);
		body.setProperty(INVENTORY_ITEM_ID_PROPERTY, ex.getInventoryItemId());
		body.setProperty(REQUESTED_QUANTITY_PROPERTY, ex.getRequestedQuantity().value());
		body.setProperty(AVAILABLE_QUANTITY_PROPERTY, ex.getAvailableQuantity().value());
		return handleExceptionInternal(ex, body, new HttpHeaders(), HttpStatus.UNPROCESSABLE_CONTENT, request);
	}

	@ExceptionHandler(NotFoundException.class)
	ResponseEntity<Object> handleNotFoundException(NotFoundException ex, WebRequest request) {
		return problem(ex, HttpStatus.NOT_FOUND, "Recurso não encontrado", ex.getMessage(), request);
	}

	/**
	 * Login com usuário inexistente, senha errada ou funcionário inativo: sempre a mesma
	 * resposta, para não revelar quais logins existem.
	 */
	@ExceptionHandler(InvalidCredentialsException.class)
	ResponseEntity<Object> handleInvalidCredentials(InvalidCredentialsException ex, WebRequest request) {
		return problem(ex, HttpStatus.UNAUTHORIZED, "Credenciais inválidas", ex.getMessage(), request);
	}

	/**
	 * Outra operação mudou o registro (lock otimista) ou disputou o mesmo registro no banco
	 * (deadlock ou lock não obtido). Nos dois casos nada foi gravado, e basta repetir.
	 */
	@ExceptionHandler(ConcurrencyFailureException.class)
	ResponseEntity<Object> handleConcurrencyFailure(ConcurrencyFailureException ex, WebRequest request) {
		log.warn("Conflito de concorrência: {}", ex.getMostSpecificCause().getMessage());
		return problem(ex, HttpStatus.CONFLICT, "Conflito de atualização",
				"O registro foi alterado por outra operação. Consulte-o novamente e repita a operação.", request);
	}

	@ExceptionHandler(DataIntegrityViolationException.class)
	ResponseEntity<Object> handleDataIntegrityViolation(DataIntegrityViolationException ex, WebRequest request) {
		// A mensagem original traz o SQL e o nome da constraint: fica só no log
		log.warn("Violação de integridade dos dados: {}", ex.getMostSpecificCause().getMessage());
		return problem(ex, HttpStatus.CONFLICT, "Conflito com os dados existentes",
				"A operação conflita com dados já cadastrados, como um registro duplicado ou em uso.", request);
	}

	/**
	 * Devolve as exceções de segurança lançadas dentro dos controllers (ex.:
	 * {@code @PreAuthorize}) para o Spring Security, que responde 401/403 pelo
	 * {@code ProblemDetailSecurityHandler}. Sem isto, cairiam no tratamento genérico (500).
	 */
	@ExceptionHandler({ AccessDeniedException.class, AuthenticationException.class })
	void rethrowSecurityException(RuntimeException ex) {
		throw ex;
	}

	@ExceptionHandler(Exception.class)
	ResponseEntity<Object> handleUnexpectedException(Exception ex, WebRequest request) {
		log.error("Erro inesperado ao processar a requisição", ex);
		return problem(ex, HttpStatus.INTERNAL_SERVER_ERROR, "Erro interno",
				"Ocorreu um erro inesperado. Tente novamente mais tarde.", request);
	}

	@Override
	protected ResponseEntity<Object> handleMethodArgumentNotValid(MethodArgumentNotValidException ex,
			HttpHeaders headers, HttpStatusCode status, WebRequest request) {
		List<FieldErrorResponseModel> errors = ex.getBindingResult()
			.getAllErrors()
			.stream()
			.map(error -> toFieldError(error, error.getObjectName()))
			.toList();
		return handleExceptionInternal(ex, invalidRequest(status, errors), headers, status, request);
	}

	@Override
	protected ResponseEntity<Object> handleHandlerMethodValidationException(HandlerMethodValidationException ex,
			HttpHeaders headers, HttpStatusCode status, WebRequest request) {
		List<FieldErrorResponseModel> errors = new ArrayList<>();
		ex.getParameterValidationResults().forEach(result -> result.getResolvableErrors()
			.forEach(error -> errors.add(toFieldError(error, result.getMethodParameter().getParameterName()))));
		return handleExceptionInternal(ex, invalidRequest(status, errors), headers, status, request);
	}

	/**
	 * Ponto por onde passam todas as respostas, inclusive as das exceções do Spring MVC:
	 * preenche {@code instance} com o caminho da requisição.
	 */
	@Override
	protected ResponseEntity<Object> createResponseEntity(Object body, HttpHeaders headers,
			HttpStatusCode statusCode, WebRequest request) {
		if (body instanceof ProblemDetail problemDetail && problemDetail.getInstance() == null
				&& request instanceof ServletWebRequest servletWebRequest) {
			problemDetail.setInstance(URI.create(servletWebRequest.getRequest().getRequestURI()));
		}
		return super.createResponseEntity(body, headers, statusCode, request);
	}

	private ResponseEntity<Object> problem(Exception ex, HttpStatus status, String title, String detail,
			WebRequest request) {
		ProblemDetail body = ProblemDetail.forStatusAndDetail(status, detail);
		body.setTitle(title);
		return handleExceptionInternal(ex, body, new HttpHeaders(), status, request);
	}

	private static ProblemDetail invalidRequest(HttpStatusCode status, List<FieldErrorResponseModel> errors) {
		ProblemDetail body = ProblemDetail.forStatusAndDetail(status, "Um ou mais campos da requisição são inválidos.");
		body.setTitle("Requisição inválida");
		body.setProperty(ERRORS_PROPERTY, errors);
		return body;
	}

	/** Campos do corpo usam o nome do campo; parâmetros e erros globais, o nome do parâmetro/objeto. */
	private static FieldErrorResponseModel toFieldError(MessageSourceResolvable error, String fallbackName) {
		String field = error instanceof FieldError fieldError ? fieldError.getField() : fallbackName;
		return new FieldErrorResponseModel(field, error.getDefaultMessage());
	}

}
