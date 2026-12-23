package com.techchallenge.autorepair.infrastructure.controllers;

import java.util.List;

import com.techchallenge.autorepair.core.application.ServiceOrderApplication;
import com.techchallenge.autorepair.core.domain.commands.serviceorder.CheckServiceOrderStatusCommand;
import com.techchallenge.autorepair.infrastructure.dto.api.requestmodel.ServiceOrderStatusQueryRequestModel;
import com.techchallenge.autorepair.infrastructure.dto.api.responsemodel.ServiceOrderTrackingResponseModel;
import com.techchallenge.autorepair.infrastructure.mappers.ServiceOrderMapper;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Acompanhamento de OS pelo cliente (fluxo 2.3 do Event Storming, ADR-0007, issue #37):
 * endpoint público, sem JWT ({@code ServiceOrderTrackingSecurityConfig}). O documento e a
 * placa vão no corpo de um POST, e não na URL, para o CPF/CNPJ não ficar nos logs de
 * acesso. Converte o {@link ServiceOrderStatusQueryRequestModel} no
 * {@link CheckServiceOrderStatusCommand} antes de chamar a {@link ServiceOrderApplication}
 * (ADR-0017).
 */
@RestController
@RequestMapping(ServiceOrderTrackingController.PATH)
@Tag(name = "Acompanhamento de OS",
		description = "Consulta pública do cliente ao andamento das OS do seu veículo, com CPF/CNPJ e placa.")
public class ServiceOrderTrackingController {

	public static final String PATH = "/service-order-tracking";

	private final ServiceOrderApplication serviceOrderApplication;

	public ServiceOrderTrackingController(ServiceOrderApplication serviceOrderApplication) {
		this.serviceOrderApplication = serviceOrderApplication;
	}

	@PostMapping
	@SecurityRequirements
	@Operation(summary = "Consulta o andamento das OS do veículo do cliente",
			description = "Endpoint público, sem token. O cliente informa o CPF/CNPJ e a placa do veículo; a consulta "
					+ "só é atendida se o veículo for dele, e devolve as OS desse veículo atendidas para ele, das "
					+ "mais recentes para as mais antigas, com o status atual, as datas de cada etapa, o orçamento "
					+ "e o histórico de status. A lista vem vazia se o veículo ainda não tiver OS.")
	@ApiResponse(responseCode = "200", description = "OS do veículo do cliente.")
	@ApiResponse(responseCode = "400", description = "Documento ou placa não informados, ou tipo de documento inválido.",
			content = @Content(mediaType = "application/problem+json",
					schema = @Schema(implementation = ProblemDetail.class)))
	@ApiResponse(responseCode = "404",
			description = "Documento não cadastrado, placa não cadastrada ou placa de outro cliente (mesma resposta "
					+ "nos três casos).",
			content = @Content(mediaType = "application/problem+json",
					schema = @Schema(implementation = ProblemDetail.class)))
	@ApiResponse(responseCode = "422", description = "CPF/CNPJ ou placa com formato inválido.",
			content = @Content(mediaType = "application/problem+json",
					schema = @Schema(implementation = ProblemDetail.class)))
	public List<ServiceOrderTrackingResponseModel> checkServiceOrderStatus(
			@Valid @RequestBody ServiceOrderStatusQueryRequestModel request) {
		// O RequestModel vira o comando do core aqui, na borda (ADR-0017)
		CheckServiceOrderStatusCommand command = ServiceOrderMapper.toCheckStatusCommand(request);
		return serviceOrderApplication.checkServiceOrderStatus(command)
			.stream()
			.map(ServiceOrderMapper::toTrackingResponse)
			.toList();
	}

}
