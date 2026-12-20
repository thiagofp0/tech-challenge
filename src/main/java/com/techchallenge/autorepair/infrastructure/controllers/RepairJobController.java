package com.techchallenge.autorepair.infrastructure.controllers;

import java.net.URI;
import java.util.UUID;

import com.techchallenge.autorepair.core.application.RepairJobApplication;
import com.techchallenge.autorepair.core.domain.base.query.pagination.Pagination;
import com.techchallenge.autorepair.core.domain.entities.RepairJob;
import com.techchallenge.autorepair.infrastructure.dto.api.requestmodel.RepairJobDetailsRequestModel;
import com.techchallenge.autorepair.infrastructure.dto.api.responsemodel.PageResponseModel;
import com.techchallenge.autorepair.infrastructure.dto.api.responsemodel.RepairJobResponseModel;
import com.techchallenge.autorepair.infrastructure.mappers.PageMapper;
import com.techchallenge.autorepair.infrastructure.mappers.RepairJobMapper;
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
 * Catálogo de serviços (requisito do enunciado): cadastro, listagem, detalhes, edição,
 * exclusão (ou inativação) e reativação. Exige o JWT das APIs administrativas (ADR-0008).
 * <p>
 * Cada endpoint converte a requisição no comando do core pelo {@link RepairJobMapper}
 * antes de chamar a {@link RepairJobApplication} (ADR-0017). Os erros saem como
 * {@link ProblemDetail} (ADR-0011).
 */
@RestController
@RequestMapping(RepairJobController.PATH)
@Tag(name = "Catálogo de serviços", description = "Serviços que a oficina oferece, com o preço de tabela.")
@ApiResponse(responseCode = "401", description = "Token ausente, inválido ou expirado.",
		content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
public class RepairJobController {

	public static final String PATH = "/repair-jobs";

	private final RepairJobApplication repairJobApplication;

	public RepairJobController(RepairJobApplication repairJobApplication) {
		this.repairJobApplication = repairJobApplication;
	}

	@PostMapping
	@Operation(summary = "Cadastra um serviço no catálogo", description = "O serviço nasce ativo.")
	@ApiResponse(responseCode = "201", description = "Serviço cadastrado. O cabeçalho Location aponta para ele.")
	@ApiResponse(responseCode = "400", description = "Campos ausentes ou inválidos.", content = @Content(
			mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
	@ApiResponse(responseCode = "409", description = "Outro serviço com o mesmo nome foi gravado ao mesmo tempo.",
			content = @Content(mediaType = "application/problem+json",
					schema = @Schema(implementation = ProblemDetail.class)))
	@ApiResponse(responseCode = "422", description = "Já existe um serviço com este nome, ativo ou inativo.",
			content = @Content(mediaType = "application/problem+json",
					schema = @Schema(implementation = ProblemDetail.class)))
	public ResponseEntity<RepairJobResponseModel> registerRepairJob(@Valid @RequestBody RepairJobDetailsRequestModel request) {
		RepairJob repairJob = repairJobApplication.registerRepairJob(RepairJobMapper.toRegisterCommand(request));
		return ResponseEntity.created(URI.create(PATH + "/" + repairJob.getId()))
			.body(RepairJobMapper.toResponse(repairJob));
	}

	@GetMapping
	@Operation(summary = "Lista os serviços do catálogo",
			description = "Ordenados por nome, com filtros opcionais por trecho do nome (sem diferenciar maiúsculas) "
					+ "e por situação. Sem o filtro de situação, lista ativos e inativos.")
	@ApiResponse(responseCode = "200", description = "Página da listagem.")
	@ApiResponse(responseCode = "400", description = "Filtro ou paginação inválidos.", content = @Content(
			mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
	public PageResponseModel<RepairJobResponseModel> searchRepairJobs(
			@Parameter(description = "Trecho do nome.") @RequestParam(required = false) @Size(max = 120) String name,
			@Parameter(description = "true lista só os ativos; false, só os inativos.")
			@RequestParam(required = false) Boolean active,
			@Parameter(description = "Página, a partir de 0.") @RequestParam(defaultValue = "0") @Min(0) int page,
			@Parameter(description = "Itens por página (1 a 100).")
			@RequestParam(defaultValue = "" + Pagination.DEFAULT_SIZE) @Min(1) @Max(Pagination.MAX_SIZE) int size) {
		return PageMapper.toResponse(
				repairJobApplication.searchRepairJobs(RepairJobMapper.toSearchCommand(name, active, page, size)),
				RepairJobMapper::toResponse);
	}

	@GetMapping("/{id}")
	@Operation(summary = "Mostra os detalhes de um serviço do catálogo")
	@ApiResponse(responseCode = "200", description = "Detalhes do serviço, ativo ou inativo.")
	@ApiResponse(responseCode = "404", description = "Serviço não encontrado.", content = @Content(
			mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
	public RepairJobResponseModel viewRepairJobDetails(@PathVariable UUID id) {
		return RepairJobMapper
			.toResponse(repairJobApplication.viewRepairJobDetails(RepairJobMapper.toViewDetailsCommand(id)));
	}

	@PutMapping("/{id}")
	@Operation(summary = "Altera os detalhes de um serviço do catálogo",
			description = "Nome, descrição e preço. A situação não muda por aqui. O novo preço vale para as próximas "
					+ "OS: as que já têm o serviço guardam o preço do momento em que ele foi adicionado.")
	@ApiResponse(responseCode = "200", description = "Serviço alterado.")
	@ApiResponse(responseCode = "400", description = "Campos ausentes ou inválidos.", content = @Content(
			mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
	@ApiResponse(responseCode = "404", description = "Serviço não encontrado.", content = @Content(
			mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
	@ApiResponse(responseCode = "409", description = "O serviço foi alterado por outra operação ao mesmo tempo.",
			content = @Content(mediaType = "application/problem+json",
					schema = @Schema(implementation = ProblemDetail.class)))
	@ApiResponse(responseCode = "422", description = "Nome já usado por outro serviço, ativo ou inativo.",
			content = @Content(mediaType = "application/problem+json",
					schema = @Schema(implementation = ProblemDetail.class)))
	public RepairJobResponseModel changeRepairJobDetails(@PathVariable UUID id,
			@Valid @RequestBody RepairJobDetailsRequestModel request) {
		return RepairJobMapper.toResponse(
				repairJobApplication.changeRepairJobDetails(RepairJobMapper.toChangeDetailsCommand(id, request)));
	}

	@DeleteMapping("/{id}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	@Operation(summary = "Exclui um serviço do catálogo",
			description = "Um serviço que nunca foi usado em OS é excluído. Um serviço que já aparece em alguma OS é "
					+ "inativado: continua nas OS que o têm, mas não pode entrar em novas, e pode ser reativado. A "
					+ "resposta é a mesma nos dois casos; GET /repair-jobs/{id} mostra se ele foi inativado (200) ou "
					+ "excluído (404).")
	@ApiResponse(responseCode = "204", description = "Serviço excluído ou inativado.")
	@ApiResponse(responseCode = "404", description = "Serviço não encontrado.", content = @Content(
			mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
	@ApiResponse(responseCode = "409",
			description = "O serviço foi alterado, ou adicionado a uma OS, por outra operação ao mesmo tempo.",
			content = @Content(mediaType = "application/problem+json",
					schema = @Schema(implementation = ProblemDetail.class)))
	public void deleteRepairJob(@PathVariable UUID id) {
		repairJobApplication.deleteRepairJob(RepairJobMapper.toDeleteCommand(id));
	}

	@PostMapping("/{id}/activation")
	@Operation(summary = "Reativa um serviço do catálogo",
			description = "O serviço volta a poder ser adicionado a novas OS. Reativar um serviço já ativo não muda "
					+ "nada.")
	@ApiResponse(responseCode = "200", description = "Serviço ativo.")
	@ApiResponse(responseCode = "404", description = "Serviço não encontrado.", content = @Content(
			mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
	@ApiResponse(responseCode = "409", description = "O serviço foi alterado por outra operação ao mesmo tempo.",
			content = @Content(mediaType = "application/problem+json",
					schema = @Schema(implementation = ProblemDetail.class)))
	public RepairJobResponseModel activateRepairJob(@PathVariable UUID id) {
		return RepairJobMapper
			.toResponse(repairJobApplication.activateRepairJob(RepairJobMapper.toActivateCommand(id)));
	}

}
