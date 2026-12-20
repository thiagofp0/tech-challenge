package com.techchallenge.autorepair.infrastructure.controllers;

import java.net.URI;

import com.techchallenge.autorepair.core.application.ServiceOrderApplication;
import com.techchallenge.autorepair.core.domain.entities.ServiceOrder;
import com.techchallenge.autorepair.infrastructure.dto.api.requestmodel.OpenServiceOrderRequest;
import com.techchallenge.autorepair.infrastructure.dto.api.responsemodel.ServiceOrderResponse;
import com.techchallenge.autorepair.infrastructure.mappers.ServiceOrderMapper;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Ordens de serviço (fluxo 1 do Event Storming). Exige o JWT das APIs administrativas
 * (ADR-0008). O status nunca é definido pela API: cada endpoint é um comando de negócio,
 * e o status muda como consequência dele (ADR-0006).
 * <p>
 * Cada endpoint converte a requisição no comando do core pelo {@link ServiceOrderMapper}
 * antes de chamar a {@link ServiceOrderApplication} (ADR-0017). Os erros saem como
 * {@link ProblemDetail} (ADR-0011).
 */
@RestController
@RequestMapping(ServiceOrderController.PATH)
@Tag(name = "Ordens de serviço", description = "Abertura e acompanhamento das ordens de serviço (OS).")
@ApiResponse(responseCode = "401", description = "Token ausente, inválido ou expirado.",
		content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
public class ServiceOrderController {

	public static final String PATH = "/service-orders";

	private final ServiceOrderApplication serviceOrderApplication;

	public ServiceOrderController(ServiceOrderApplication serviceOrderApplication) {
		this.serviceOrderApplication = serviceOrderApplication;
	}

	@PostMapping
	@Operation(summary = "Abre uma OS para o veículo de um cliente",
			description = "Identifica o cliente pelo documento (CPF/CNPJ) e o veículo pela placa, que precisa ser de "
					+ "um veículo desse cliente. Os dois precisam estar cadastrados antes. Um veículo tem no máximo uma "
					+ "OS em aberto (não entregue). A OS nasce com o status RECEIVED.")
	@ApiResponse(responseCode = "201", description = "OS aberta. O cabeçalho Location aponta para ela.")
	@ApiResponse(responseCode = "400", description = "Campos ausentes ou inválidos.", content = @Content(
			mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
	@ApiResponse(responseCode = "404",
			description = "Cliente ou veículo não cadastrado: o cadastro precisa ser feito antes de abrir a OS.",
			content = @Content(mediaType = "application/problem+json",
					schema = @Schema(implementation = ProblemDetail.class)))
	@ApiResponse(responseCode = "409",
			description = "Outra OS foi aberta para o mesmo veículo, ou o cliente ou o veículo foi excluído, ao mesmo "
					+ "tempo.",
			content = @Content(mediaType = "application/problem+json",
					schema = @Schema(implementation = ProblemDetail.class)))
	@ApiResponse(responseCode = "422",
			description = "CPF/CNPJ ou placa inválidos, veículo de outro cliente ou veículo com OS em aberto.",
			content = @Content(mediaType = "application/problem+json",
					schema = @Schema(implementation = ProblemDetail.class)))
	public ResponseEntity<ServiceOrderResponse> openServiceOrder(@Valid @RequestBody OpenServiceOrderRequest request) {
		ServiceOrder order = serviceOrderApplication.openServiceOrder(ServiceOrderMapper.toOpenCommand(request));
		return ResponseEntity.created(URI.create(PATH + "/" + order.getId()))
			.body(ServiceOrderMapper.toResponse(order));
	}

}
