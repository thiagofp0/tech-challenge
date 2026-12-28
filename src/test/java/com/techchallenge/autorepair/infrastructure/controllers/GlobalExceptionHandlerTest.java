package com.techchallenge.autorepair.infrastructure.controllers;

import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.util.UUID;

import com.techchallenge.autorepair.core.domain.enums.ServiceOrderAction;
import com.techchallenge.autorepair.core.domain.enums.ServiceOrderStatus;
import com.techchallenge.autorepair.core.domain.exceptions.DomainException;
import com.techchallenge.autorepair.core.domain.exceptions.InsufficientStockException;
import com.techchallenge.autorepair.core.domain.exceptions.InvalidCredentialsException;
import com.techchallenge.autorepair.core.domain.exceptions.InvalidServiceOrderTransitionException;
import com.techchallenge.autorepair.core.domain.exceptions.NotFoundException;
import com.techchallenge.autorepair.core.domain.valueobjects.Quantity;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.CannotAcquireLockException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Formato das respostas de erro (ADR-0011), exercitado por um controller de teste.
 * Os filtros de segurança ficam de fora: 401/403 são testados em
 * {@code ProblemDetailSecurityHandlerTest}.
 */
@WebMvcTest(controllers = GlobalExceptionHandlerTest.ErrorTestController.class)
@AutoConfigureMockMvc(addFilters = false)
@Import(GlobalExceptionHandlerTest.ErrorTestController.class)
class GlobalExceptionHandlerTest {

	private static final UUID INVENTORY_ITEM_ID = UUID.randomUUID();

	@Autowired
	private MockMvc mockMvc;

	@Test
	void domainExceptionBecomes422WithItsMessage() throws Exception {
		mockMvc.perform(get("/test/domain"))
			.andExpect(status().isUnprocessableContent())
			.andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
			.andExpect(jsonPath("$.status").value(422))
			.andExpect(jsonPath("$.title").value("Regra de negócio violada"))
			.andExpect(jsonPath("$.detail").value("A OS não pode passar de RECEIVED para FINISHED."))
			.andExpect(jsonPath("$.instance").value("/test/domain"));
	}

	@Test
	void invalidServiceOrderTransitionBecomes422WithTheStatusAndTheAction() throws Exception {
		mockMvc.perform(get("/test/invalid-transition"))
			.andExpect(status().isUnprocessableContent())
			.andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
			.andExpect(jsonPath("$.title").value("Regra de negócio violada"))
			.andExpect(jsonPath("$.detail").value("Não é possível finalizar o diagnóstico: a OS está com status "
					+ "\"Recebida\". O diagnóstico ainda não foi iniciado."))
			.andExpect(jsonPath("$.currentStatus").value("RECEIVED"))
			.andExpect(jsonPath("$.attemptedAction").value("FINISH_DIAGNOSIS"))
			.andExpect(jsonPath("$.instance").value("/test/invalid-transition"));
	}

	@Test
	void insufficientStockBecomes422WithTheItemAndTheQuantities() throws Exception {
		mockMvc.perform(get("/test/insufficient-stock"))
			.andExpect(status().isUnprocessableContent())
			.andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
			.andExpect(jsonPath("$.title").value("Regra de negócio violada"))
			.andExpect(jsonPath("$.detail")
				.value("Estoque insuficiente de \"Óleo 5W30\": quantidade solicitada 5, disponível 4,5."))
			.andExpect(jsonPath("$.inventoryItemId").value(INVENTORY_ITEM_ID.toString()))
			.andExpect(jsonPath("$.requestedQuantity").value(5.0))
			.andExpect(jsonPath("$.availableQuantity").value(4.5))
			.andExpect(jsonPath("$.instance").value("/test/insufficient-stock"));
	}

	@Test
	void notFoundExceptionBecomes404WithItsMessage() throws Exception {
		mockMvc.perform(get("/test/not-found"))
			.andExpect(status().isNotFound())
			.andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
			.andExpect(jsonPath("$.title").value("Recurso não encontrado"))
			.andExpect(jsonPath("$.detail").value("Cliente não encontrado."));
	}

	@Test
	void invalidCredentialsBecomes401WithGenericMessage() throws Exception {
		mockMvc.perform(get("/test/invalid-credentials"))
			.andExpect(status().isUnauthorized())
			.andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
			.andExpect(jsonPath("$.status").value(401))
			.andExpect(jsonPath("$.title").value("Credenciais inválidas"))
			.andExpect(jsonPath("$.detail").value("Usuário ou senha inválidos."))
			.andExpect(jsonPath("$.instance").value("/test/invalid-credentials"));
	}

	@Test
	void optimisticLockingFailureBecomes409() throws Exception {
		mockMvc.perform(get("/test/optimistic-lock"))
			.andExpect(status().isConflict())
			.andExpect(jsonPath("$.title").value("Conflito de atualização"));
	}

	@Test
	void deadlockBecomes409WithoutLeakingSql() throws Exception {
		mockMvc.perform(get("/test/deadlock"))
			.andExpect(status().isConflict())
			.andExpect(jsonPath("$.title").value("Conflito de atualização"))
			.andExpect(jsonPath("$.detail").value(
					"O registro foi alterado por outra operação. Consulte-o novamente e repita a operação."));
	}

	@Test
	void dataIntegrityViolationBecomes409WithoutLeakingSql() throws Exception {
		mockMvc.perform(get("/test/data-integrity"))
			.andExpect(status().isConflict())
			.andExpect(jsonPath("$.title").value("Conflito com os dados existentes"))
			.andExpect(jsonPath("$.detail").value(
					"A operação conflita com dados já cadastrados, como um registro duplicado ou em uso."));
	}

	@Test
	void unexpectedExceptionBecomes500WithoutLeakingItsMessage() throws Exception {
		mockMvc.perform(get("/test/unexpected"))
			.andExpect(status().isInternalServerError())
			.andExpect(jsonPath("$.title").value("Erro interno"))
			.andExpect(jsonPath("$.detail").value("Ocorreu um erro inesperado. Tente novamente mais tarde."));
	}

	@Test
	void invalidBodyBecomes400ListingTheInvalidFields() throws Exception {
		mockMvc.perform(post("/test/body").contentType(MediaType.APPLICATION_JSON)
				.content("{\"name\": \" \", \"quantity\": 0}"))
			.andExpect(status().isBadRequest())
			.andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
			.andExpect(jsonPath("$.title").value("Requisição inválida"))
			.andExpect(jsonPath("$.detail").value("Um ou mais campos da requisição são inválidos."))
			.andExpect(jsonPath("$.errors", hasSize(2)))
			.andExpect(jsonPath("$.errors[*].field").value(containsInAnyOrder("name", "quantity")))
			.andExpect(jsonPath("$.errors[*].message")
				.value(containsInAnyOrder("não deve estar em branco", "deve ser maior que 0")));
	}

	@Test
	void invalidRequestParameterBecomes400ListingTheParameter() throws Exception {
		mockMvc.perform(get("/test/param").param("quantity", "-1"))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.title").value("Requisição inválida"))
			.andExpect(jsonPath("$.errors[0].field").value("quantity"))
			.andExpect(jsonPath("$.errors[0].message").value("deve ser maior que 0"));
	}

	@Test
	void malformedJsonBecomes400() throws Exception {
		mockMvc.perform(post("/test/body").contentType(MediaType.APPLICATION_JSON).content("{\"name\":"))
			.andExpect(status().isBadRequest())
			.andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
			.andExpect(jsonPath("$.title").value("Corpo da requisição inválido"));
	}

	@Test
	void missingRequestParameterBecomes400() throws Exception {
		mockMvc.perform(get("/test/param"))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.title").value("Parâmetro obrigatório ausente"))
			.andExpect(jsonPath("$.detail").value("O parâmetro obrigatório 'quantity' não foi informado."));
	}

	@Test
	void pathVariableOfWrongTypeBecomes400() throws Exception {
		mockMvc.perform(get("/test/typed/not-a-uuid"))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.title").value("Parâmetro inválido"))
			.andExpect(jsonPath("$.detail").value("O valor 'not-a-uuid' não é válido para 'id'."));
	}

	@Test
	void unsupportedMethodBecomes405() throws Exception {
		mockMvc.perform(delete("/test/domain"))
			.andExpect(status().isMethodNotAllowed())
			.andExpect(jsonPath("$.title").value("Método não permitido"))
			.andExpect(jsonPath("$.detail").value("O método 'DELETE' não é suportado neste recurso."));
	}

	@Test
	void unknownPathBecomes404() throws Exception {
		mockMvc.perform(get("/test/does-not-exist"))
			.andExpect(status().isNotFound())
			.andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
			.andExpect(jsonPath("$.title").value("Recurso não encontrado"))
			.andExpect(jsonPath("$.detail").value("O recurso 'test/does-not-exist' não existe."))
			.andExpect(jsonPath("$.instance").value("/test/does-not-exist"));
	}

	@RestController
	@RequestMapping("/test")
	static class ErrorTestController {

		@GetMapping("/domain")
		void domain() {
			throw new DomainException("A OS não pode passar de RECEIVED para FINISHED.");
		}

		@GetMapping("/invalid-transition")
		void invalidTransition() {
			throw new InvalidServiceOrderTransitionException(ServiceOrderStatus.RECEIVED,
					ServiceOrderAction.FINISH_DIAGNOSIS, "O diagnóstico ainda não foi iniciado.");
		}

		@GetMapping("/insufficient-stock")
		void insufficientStock() {
			throw new InsufficientStockException(INVENTORY_ITEM_ID, "Óleo 5W30", Quantity.of(5),
					Quantity.of(new BigDecimal("4.5")));
		}

		@GetMapping("/not-found")
		void notFound() {
			throw new NotFoundException("Cliente não encontrado.");
		}

		@GetMapping("/invalid-credentials")
		void invalidCredentials() {
			throw new InvalidCredentialsException();
		}

		@GetMapping("/optimistic-lock")
		void optimisticLock() {
			throw new OptimisticLockingFailureException("version mismatch");
		}

		@GetMapping("/deadlock")
		void deadlock() {
			throw new CannotAcquireLockException("UPDATE inventory_item: deadlock detected");
		}

		@GetMapping("/data-integrity")
		void dataIntegrity() {
			throw new DataIntegrityViolationException("duplicate key value violates unique constraint");
		}

		@GetMapping("/unexpected")
		void unexpected() {
			throw new IllegalStateException("detalhe interno que não deve vazar");
		}

		@PostMapping("/body")
		void body(@Valid @RequestBody Payload payload) {
		}

		@GetMapping("/param")
		void param(@RequestParam @Positive int quantity) {
		}

		@GetMapping("/typed/{id}")
		void typed(@PathVariable UUID id) {
		}

	}

	record Payload(@NotBlank String name, @Positive int quantity) {
	}

}
