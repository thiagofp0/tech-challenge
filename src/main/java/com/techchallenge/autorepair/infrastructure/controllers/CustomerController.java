package com.techchallenge.autorepair.infrastructure.controllers;

import java.net.URI;
import java.util.UUID;

import com.techchallenge.autorepair.core.application.CustomerApplication;
import com.techchallenge.autorepair.core.domain.base.query.pagination.Pagination;
import com.techchallenge.autorepair.core.domain.entities.Customer;
import com.techchallenge.autorepair.core.domain.enums.DocumentType;
import com.techchallenge.autorepair.infrastructure.dto.api.requestmodel.CustomerDetailsRequestModel;
import com.techchallenge.autorepair.infrastructure.dto.api.responsemodel.CustomerResponseModel;
import com.techchallenge.autorepair.infrastructure.dto.api.responsemodel.PageResponseModel;
import com.techchallenge.autorepair.infrastructure.mappers.CustomerMapper;
import com.techchallenge.autorepair.infrastructure.mappers.PageMapper;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Clientes: identificação e cadastro (fluxo 1.1 do Event Storming), detalhes, edição e
 * exclusão. Exige o JWT das APIs administrativas (ADR-0008).
 * <p>
 * Cada endpoint converte a requisição no comando do core pelo {@link CustomerMapper}
 * antes de chamar a {@link CustomerApplication} (ADR-0017). Os erros saem como
 * {@link ProblemDetail} (ADR-0011).
 */
@RestController
@RequestMapping(CustomerController.PATH)
@Tag(name = "Clientes", description = "Clientes da oficina, identificados por CPF ou CNPJ.")
@ApiResponse(responseCode = "401", description = "Token ausente, inválido ou expirado.",
		content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
public class CustomerController {

	public static final String PATH = "/customers";

	private final CustomerApplication customerApplication;

	public CustomerController(CustomerApplication customerApplication) {
		this.customerApplication = customerApplication;
	}

	@PostMapping
	@Operation(summary = "Cadastra um cliente",
			description = "Valida o CPF/CNPJ (tamanho e dígitos verificadores), o e-mail e o telefone. O documento "
					+ "não pode ser de outro cliente.")
	@ApiResponse(responseCode = "201", description = "Cliente cadastrado. O cabeçalho Location aponta para ele.")
	@ApiResponse(responseCode = "400", description = "Campos ausentes ou inválidos.", content = @Content(
			mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
	@ApiResponse(responseCode = "409", description = "Outro cliente com o mesmo documento foi gravado ao mesmo tempo.",
			content = @Content(mediaType = "application/problem+json",
					schema = @Schema(implementation = ProblemDetail.class)))
	@ApiResponse(responseCode = "422",
			description = "CPF/CNPJ, e-mail ou telefone inválidos, ou já existe um cliente com este documento.",
			content = @Content(mediaType = "application/problem+json",
					schema = @Schema(implementation = ProblemDetail.class)))
	public ResponseEntity<CustomerResponseModel> registerCustomer(@Valid @RequestBody CustomerDetailsRequestModel request) {
		Customer customer = customerApplication.registerCustomer(CustomerMapper.toRegisterCommand(request));
		return ResponseEntity.created(URI.create(PATH + "/" + customer.getId()))
			.body(CustomerMapper.toResponse(customer));
	}

	@GetMapping
	@Operation(summary = "Lista e pesquisa os clientes",
			description = "Ordenados por nome, com filtros opcionais que podem ser combinados: trecho do nome (sem "
					+ "diferenciar maiúsculas) e documento exato (documentType e documentNumber juntos, validados "
					+ "como no cadastro). Pelo documento, a página traz o cliente ou vem vazia (cliente não "
					+ "identificado).")
	@ApiResponse(responseCode = "200", description = "Página da listagem.")
	@ApiResponse(responseCode = "400", description = "Filtro ou paginação inválidos.", content = @Content(
			mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
	@ApiResponse(responseCode = "422", description = "Documento incompleto ou inválido.", content = @Content(
			mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
	public PageResponseModel<CustomerResponseModel> searchCustomers(
			@Parameter(description = "Trecho do nome.") @RequestParam(required = false) @Size(max = 150) String name,
			@Parameter(description = "Tipo do documento: CPF ou CNPJ. Exige documentNumber.")
			@RequestParam(required = false) DocumentType documentType,
			@Parameter(description = "Número do documento, com ou sem pontuação. Exige documentType.")
			@RequestParam(required = false) @Size(max = 18) String documentNumber,
			@Parameter(description = "Página, a partir de 0.") @RequestParam(defaultValue = "0") @Min(0) int page,
			@Parameter(description = "Itens por página (1 a 100).")
			@RequestParam(defaultValue = "" + Pagination.DEFAULT_SIZE) @Min(1) @Max(Pagination.MAX_SIZE) int size) {
		return PageMapper.toResponse(
				customerApplication.searchCustomers(
						CustomerMapper.toSearchCommand(name, documentType, documentNumber, page, size)),
				CustomerMapper::toResponse);
	}

	@GetMapping("/{id}")
	@Operation(summary = "Mostra os dados de um cliente")
	@ApiResponse(responseCode = "200", description = "Dados do cliente.")
	@ApiResponse(responseCode = "404", description = "Cliente não encontrado.", content = @Content(
			mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
	public CustomerResponseModel viewCustomerDetails(@PathVariable UUID id) {
		return CustomerMapper
			.toResponse(customerApplication.viewCustomerDetails(CustomerMapper.toViewDetailsCommand(id)));
	}

	@PutMapping("/{id}")
	@Operation(summary = "Altera os dados de um cliente",
			description = "Nome, documento, e-mail e telefone, com as mesmas validações do cadastro. O documento pode "
					+ "mudar (ex.: correção de digitação), desde que não seja de outro cliente.")
	@ApiResponse(responseCode = "200", description = "Cliente alterado.")
	@ApiResponse(responseCode = "400", description = "Campos ausentes ou inválidos.", content = @Content(
			mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
	@ApiResponse(responseCode = "404", description = "Cliente não encontrado.", content = @Content(
			mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
	@ApiResponse(responseCode = "409",
			description = "O cliente foi alterado por outra operação, ou outro cliente gravou o mesmo documento, ao "
					+ "mesmo tempo.",
			content = @Content(mediaType = "application/problem+json",
					schema = @Schema(implementation = ProblemDetail.class)))
	@ApiResponse(responseCode = "422",
			description = "CPF/CNPJ, e-mail ou telefone inválidos, ou documento de outro cliente.",
			content = @Content(mediaType = "application/problem+json",
					schema = @Schema(implementation = ProblemDetail.class)))
	public CustomerResponseModel changeCustomerDetails(@PathVariable UUID id,
			@Valid @RequestBody CustomerDetailsRequestModel request) {
		return CustomerMapper.toResponse(
				customerApplication.changeCustomerDetails(CustomerMapper.toChangeDetailsCommand(id, request)));
	}

	@DeleteMapping("/{id}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	@Operation(summary = "Exclui um cliente",
			description = "Só é possível excluir um cliente sem OS e sem veículos cadastrados.")
	@ApiResponse(responseCode = "204", description = "Cliente excluído.")
	@ApiResponse(responseCode = "404", description = "Cliente não encontrado.", content = @Content(
			mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
	@ApiResponse(responseCode = "409",
			description = "O cliente foi alterado, ou ganhou um veículo ou uma OS, por outra operação ao mesmo tempo.",
			content = @Content(mediaType = "application/problem+json",
					schema = @Schema(implementation = ProblemDetail.class)))
	@ApiResponse(responseCode = "422", description = "O cliente tem OS associada ou veículos cadastrados.",
			content = @Content(mediaType = "application/problem+json",
					schema = @Schema(implementation = ProblemDetail.class)))
	public void deleteCustomer(@PathVariable UUID id) {
		customerApplication.deleteCustomer(CustomerMapper.toDeleteCommand(id));
	}

}
