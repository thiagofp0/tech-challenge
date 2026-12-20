package com.techchallenge.autorepair.infrastructure.controllers;

import java.net.URI;
import java.util.UUID;

import com.techchallenge.autorepair.core.application.VehicleApplication;
import com.techchallenge.autorepair.core.domain.base.query.pagination.Pagination;
import com.techchallenge.autorepair.core.domain.entities.Vehicle;
import com.techchallenge.autorepair.infrastructure.dto.api.requestmodel.RegisterVehicleRequestModel;
import com.techchallenge.autorepair.infrastructure.dto.api.requestmodel.TransferVehicleRequestModel;
import com.techchallenge.autorepair.infrastructure.dto.api.requestmodel.VehicleDetailsRequestModel;
import com.techchallenge.autorepair.infrastructure.dto.api.responsemodel.PageResponseModel;
import com.techchallenge.autorepair.infrastructure.dto.api.responsemodel.VehicleResponseModel;
import com.techchallenge.autorepair.infrastructure.mappers.PageMapper;
import com.techchallenge.autorepair.infrastructure.mappers.VehicleMapper;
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
 * Veículos: identificação e cadastro (fluxo 1.2 do Event Storming), detalhes, edição,
 * transferência para outro cliente e exclusão. Exige o JWT das APIs administrativas
 * (ADR-0008).
 * <p>
 * O veículo é um agregado próprio, ligado ao cliente só pelo id: por isso as rotas ficam
 * em {@value #PATH}, e a "Tela de veículos do cliente" é a listagem filtrada por
 * {@code customerId}. Cada endpoint converte a requisição no comando do core pelo
 * {@link VehicleMapper} antes de chamar a {@link VehicleApplication} (ADR-0017). Os erros
 * saem como {@link ProblemDetail} (ADR-0011).
 */
@RestController
@RequestMapping(VehicleController.PATH)
@Tag(name = "Veículos", description = "Veículos dos clientes, identificados pela placa.")
@ApiResponse(responseCode = "401", description = "Token ausente, inválido ou expirado.",
		content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
public class VehicleController {

	public static final String PATH = "/vehicles";

	private final VehicleApplication vehicleApplication;

	public VehicleController(VehicleApplication vehicleApplication) {
		this.vehicleApplication = vehicleApplication;
	}

	@PostMapping
	@Operation(summary = "Cadastra um veículo de um cliente",
			description = "Valida a placa (padrão antigo ABC1234 ou Mercosul ABC1D23) e o ano do modelo. O cliente "
					+ "precisa existir, e a placa é única no sistema: não pode ser de outro veículo, nem de outro "
					+ "cliente.")
	@ApiResponse(responseCode = "201", description = "Veículo cadastrado. O cabeçalho Location aponta para ele.")
	@ApiResponse(responseCode = "400", description = "Campos ausentes ou inválidos.", content = @Content(
			mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
	@ApiResponse(responseCode = "404", description = "Cliente não encontrado.", content = @Content(
			mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
	@ApiResponse(responseCode = "409",
			description = "Outro veículo com a mesma placa foi gravado, ou o cliente foi excluído, ao mesmo tempo.",
			content = @Content(mediaType = "application/problem+json",
					schema = @Schema(implementation = ProblemDetail.class)))
	@ApiResponse(responseCode = "422",
			description = "Placa ou ano do modelo inválidos, ou já existe um veículo com esta placa.",
			content = @Content(mediaType = "application/problem+json",
					schema = @Schema(implementation = ProblemDetail.class)))
	public ResponseEntity<VehicleResponseModel> registerVehicle(@Valid @RequestBody RegisterVehicleRequestModel request) {
		Vehicle vehicle = vehicleApplication.registerVehicle(VehicleMapper.toRegisterCommand(request));
		return ResponseEntity.created(URI.create(PATH + "/" + vehicle.getId())).body(VehicleMapper.toResponse(vehicle));
	}

	@GetMapping
	@Operation(summary = "Lista os veículos e pesquisa a placa nos veículos de um cliente",
			description = "Ordenados pela placa, com filtros opcionais que podem ser combinados: cliente dono "
					+ "(a tela de veículos do cliente) e placa exata, validada como no cadastro. Com os dois, a "
					+ "página traz o veículo ou vem vazia (veículo não identificado).")
	@ApiResponse(responseCode = "200", description = "Página da listagem.")
	@ApiResponse(responseCode = "400", description = "Filtro ou paginação inválidos.", content = @Content(
			mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
	@ApiResponse(responseCode = "404", description = "Cliente do filtro não encontrado.", content = @Content(
			mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
	@ApiResponse(responseCode = "422", description = "Placa inválida.", content = @Content(
			mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
	public PageResponseModel<VehicleResponseModel> searchVehicles(
			@Parameter(description = "Identificador do cliente dono.") @RequestParam(required = false) UUID customerId,
			@Parameter(description = "Placa exata, com ou sem hífen.")
			@RequestParam(required = false) @Size(max = 8) String licensePlate,
			@Parameter(description = "Página, a partir de 0.") @RequestParam(defaultValue = "0") @Min(0) int page,
			@Parameter(description = "Itens por página (1 a 100).")
			@RequestParam(defaultValue = "" + Pagination.DEFAULT_SIZE) @Min(1) @Max(Pagination.MAX_SIZE) int size) {
		return PageMapper.toResponse(
				vehicleApplication.searchVehicles(VehicleMapper.toSearchCommand(customerId, licensePlate, page, size)),
				VehicleMapper::toResponse);
	}

	@GetMapping("/{id}")
	@Operation(summary = "Mostra os dados de um veículo")
	@ApiResponse(responseCode = "200", description = "Dados do veículo.")
	@ApiResponse(responseCode = "404", description = "Veículo não encontrado.", content = @Content(
			mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
	public VehicleResponseModel viewVehicleDetails(@PathVariable UUID id) {
		return VehicleMapper.toResponse(vehicleApplication.viewVehicleDetails(VehicleMapper.toViewDetailsCommand(id)));
	}

	@PutMapping("/{id}")
	@Operation(summary = "Altera os dados de um veículo",
			description = "Placa, marca, modelo e ano, com as mesmas validações do cadastro. A placa pode mudar "
					+ "(ex.: conversão para o padrão Mercosul), desde que não seja de outro veículo. O dono só muda "
					+ "pela transferência.")
	@ApiResponse(responseCode = "200", description = "Veículo alterado.")
	@ApiResponse(responseCode = "400", description = "Campos ausentes ou inválidos.", content = @Content(
			mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
	@ApiResponse(responseCode = "404", description = "Veículo não encontrado.", content = @Content(
			mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
	@ApiResponse(responseCode = "409",
			description = "O veículo foi alterado por outra operação, ou outro veículo gravou a mesma placa, ao "
					+ "mesmo tempo.",
			content = @Content(mediaType = "application/problem+json",
					schema = @Schema(implementation = ProblemDetail.class)))
	@ApiResponse(responseCode = "422",
			description = "Placa ou ano do modelo inválidos, ou placa de outro veículo.",
			content = @Content(mediaType = "application/problem+json",
					schema = @Schema(implementation = ProblemDetail.class)))
	public VehicleResponseModel changeVehicleDetails(@PathVariable UUID id,
			@Valid @RequestBody VehicleDetailsRequestModel request) {
		return VehicleMapper
			.toResponse(vehicleApplication.changeVehicleDetails(VehicleMapper.toChangeDetailsCommand(id, request)));
	}

	@PostMapping("/{id}/transfer")
	@Operation(summary = "Transfere um veículo para outro cliente",
			description = "Quando o veículo muda de dono. O novo dono precisa existir e ser outro cliente. As OS já "
					+ "abertas continuam com o cliente atendido nelas, e a consulta de status passa a valer só "
					+ "para o novo dono.")
	@ApiResponse(responseCode = "200", description = "Veículo transferido.")
	@ApiResponse(responseCode = "400", description = "Cliente não informado.", content = @Content(
			mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
	@ApiResponse(responseCode = "404", description = "Veículo ou cliente não encontrado.", content = @Content(
			mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
	@ApiResponse(responseCode = "409",
			description = "O veículo foi alterado, ou o cliente foi excluído, por outra operação ao mesmo tempo.",
			content = @Content(mediaType = "application/problem+json",
					schema = @Schema(implementation = ProblemDetail.class)))
	@ApiResponse(responseCode = "422", description = "O veículo já pertence a este cliente.", content = @Content(
			mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
	public VehicleResponseModel transferVehicle(@PathVariable UUID id, @Valid @RequestBody TransferVehicleRequestModel request) {
		return VehicleMapper
			.toResponse(vehicleApplication.transferVehicle(VehicleMapper.toTransferCommand(id, request)));
	}

	@DeleteMapping("/{id}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	@Operation(summary = "Exclui um veículo", description = "Só é possível excluir um veículo sem OS associada.")
	@ApiResponse(responseCode = "204", description = "Veículo excluído.")
	@ApiResponse(responseCode = "404", description = "Veículo não encontrado.", content = @Content(
			mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
	@ApiResponse(responseCode = "409",
			description = "O veículo foi alterado, ou ganhou uma OS, por outra operação ao mesmo tempo.",
			content = @Content(mediaType = "application/problem+json",
					schema = @Schema(implementation = ProblemDetail.class)))
	@ApiResponse(responseCode = "422", description = "O veículo tem OS associada.", content = @Content(
			mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
	public void deleteVehicle(@PathVariable UUID id) {
		vehicleApplication.deleteVehicle(VehicleMapper.toDeleteCommand(id));
	}

}
