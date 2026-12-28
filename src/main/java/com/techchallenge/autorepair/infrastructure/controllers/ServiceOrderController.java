package com.techchallenge.autorepair.infrastructure.controllers;

import java.net.URI;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import com.techchallenge.autorepair.core.application.DiagnosisApplication;
import com.techchallenge.autorepair.core.application.ExecutionApplication;
import com.techchallenge.autorepair.core.application.ServiceOrderApplication;
import com.techchallenge.autorepair.core.domain.base.query.pagination.Pagination;
import com.techchallenge.autorepair.core.domain.entities.ServiceOrder;
import com.techchallenge.autorepair.core.domain.enums.ServiceOrderStatus;
import com.techchallenge.autorepair.infrastructure.dto.api.requestmodel.AddInventoryItemRequestModel;
import com.techchallenge.autorepair.infrastructure.dto.api.requestmodel.AddRepairJobRequestModel;
import com.techchallenge.autorepair.infrastructure.dto.api.requestmodel.OpenServiceOrderRequestModel;
import com.techchallenge.autorepair.infrastructure.dto.api.requestmodel.UseInventoryItemRequestModel;
import com.techchallenge.autorepair.infrastructure.dto.api.responsemodel.AverageExecutionTimeResponseModel;
import com.techchallenge.autorepair.infrastructure.dto.api.responsemodel.FinishDiagnosisResponseModel;
import com.techchallenge.autorepair.infrastructure.dto.api.responsemodel.FinishExecutionResponseModel;
import com.techchallenge.autorepair.infrastructure.dto.api.responsemodel.PageResponseModel;
import com.techchallenge.autorepair.infrastructure.dto.api.responsemodel.ServiceOrderResponseModel;
import com.techchallenge.autorepair.infrastructure.dto.api.responsemodel.ServiceOrderSummaryResponseModel;
import com.techchallenge.autorepair.infrastructure.mappers.PageMapper;
import com.techchallenge.autorepair.infrastructure.mappers.ServiceOrderMapper;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Ordens de serviço (fluxo 1 do Event Storming). Exige o JWT das APIs administrativas
 * (ADR-0008). O status nunca é definido pela API: cada endpoint é um comando de negócio,
 * e o status muda como consequência dele (ADR-0006). O funcionário do token ({@code sub})
 * fica registrado em cada transição do histórico de status da OS (issue #35).
 * <p>
 * Cada endpoint converte a requisição no comando do core pelo {@link ServiceOrderMapper}
 * antes de chamar a Application da fase da OS (ADR-0017, ADR-0032):
 * {@link ServiceOrderApplication}, {@link DiagnosisApplication} ou
 * {@link ExecutionApplication}. Os erros saem como {@link ProblemDetail} (ADR-0011).
 */
@RestController
@RequestMapping(ServiceOrderController.PATH)
@Tag(name = "Ordens de serviço",
		description = "Abertura, listagem e detalhe das ordens de serviço (OS), inclusão dos serviços e das "
				+ "peças/insumos no diagnóstico, fim do diagnóstico com a geração do orçamento, execução, com o uso "
				+ "das peças/insumos, entrega e tempo médio de execução.")
@ApiResponse(responseCode = "401", description = "Token ausente, inválido ou expirado.",
		content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
@RequiredArgsConstructor
public class ServiceOrderController {

	public static final String PATH = "/service-orders";

	private static final String ADD_REPAIR_JOB_DESCRIPTION = "Só até o fim do diagnóstico (OS RECEIVED ou "
			+ "IN_DIAGNOSIS). O serviço precisa estar ativo e ainda não estar na OS; a OS guarda o nome e o preço do "
			+ "catálogo neste momento. Numa OS RECEIVED, a inclusão inicia o diagnóstico: o status muda para "
			+ "IN_DIAGNOSIS e o funcionário do token passa a ser o mecânico responsável (ADR-0022).";
	private static final String ADD_REPAIR_JOB_NOT_FOUND = "OS ou serviço do catálogo não encontrado.";
	private static final String ADD_REPAIR_JOB_CONFLICT = "A OS foi alterada por outra operação ao mesmo tempo.";
	/** Complemento do 422 das ações que movem a OS pela máquina de estados (issue #33). */
	private static final String INVALID_TRANSITION_NOTE = " Quando a ação não pode partir do status atual da OS, o "
			+ "corpo traz também currentStatus (status atual) e attemptedAction (ação tentada).";
	private static final String ADD_REPAIR_JOB_RULE_VIOLATED = "OS depois do fim do diagnóstico, serviço inativo "
			+ "ou serviço que já está na OS." + INVALID_TRANSITION_NOTE;

	private static final String RESOLVE_INVENTORY_ITEM_NOT_FOUND = "OS não encontrada, ou peça/insumo que não está "
			+ "nela.";
	private static final String RESOLVE_INVENTORY_ITEM_CONFLICT = "A OS ou o item foi alterado por outra operação ao "
			+ "mesmo tempo.";

	private final ServiceOrderApplication serviceOrderApplication;
	private final DiagnosisApplication diagnosisApplication;
	private final ExecutionApplication executionApplication;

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
	public ResponseEntity<ServiceOrderResponseModel> openServiceOrder(
			@Valid @RequestBody OpenServiceOrderRequestModel request,
			@Parameter(hidden = true) @AuthenticationPrincipal Jwt jwt) {
		ServiceOrder order = serviceOrderApplication
			.openServiceOrder(ServiceOrderMapper.toOpenCommand(request, employeeId(jwt)));
		return ResponseEntity.created(URI.create(PATH + "/" + order.getId()))
			.body(ServiceOrderMapper.toResponse(order));
	}

	@GetMapping
	@Operation(summary = "Lista as ordens de serviço",
			description = "Das mais antigas para as mais recentes pela abertura, com filtros opcionais que podem ser "
					+ "combinados: um ou mais status (repita o parâmetro), o cliente atendido e o veículo. A fila de OS "
					+ "recebidas do mecânico é status=RECEIVED. Cada OS vem resumida, com o nome do cliente, a placa e o "
					+ "total do orçamento; os itens e o histórico estão no detalhe da OS.")
	@ApiResponse(responseCode = "200", description = "Página da listagem.")
	@ApiResponse(responseCode = "400", description = "Status, filtro ou paginação inválidos.", content = @Content(
			mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
	@ApiResponse(responseCode = "404", description = "Cliente ou veículo do filtro não encontrado.", content = @Content(
			mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
	public PageResponseModel<ServiceOrderSummaryResponseModel> searchServiceOrders(
			@Parameter(description = "Status da OS; repita o parâmetro para mais de um.")
			@RequestParam(name = "status", required = false) List<ServiceOrderStatus> statuses,
			@Parameter(description = "Identificador do cliente atendido na OS.")
			@RequestParam(required = false) UUID customerId,
			@Parameter(description = "Identificador do veículo.") @RequestParam(required = false) UUID vehicleId,
			@Parameter(description = "Página, a partir de 0.") @RequestParam(defaultValue = "0") @Min(0) int page,
			@Parameter(description = "Itens por página (1 a 100).")
			@RequestParam(defaultValue = "" + Pagination.DEFAULT_SIZE) @Min(1) @Max(Pagination.MAX_SIZE) int size) {
		return PageMapper.toResponse(serviceOrderApplication.searchServiceOrders(
				ServiceOrderMapper.toSearchCommand(statuses, customerId, vehicleId, page, size)),
				ServiceOrderMapper::toResponse);
	}

	@GetMapping("/average-execution-time")
	@Operation(summary = "Calcula o tempo médio de execução das OS",
			description = "Média, por OS, do tempo corrido entre o início e o fim da execução, incluindo noites e fins "
					+ "de semana. Entram as OS cuja execução terminou no período, já entregues ou não; as com orçamento "
					+ "reprovado não foram executadas e ficam de fora. As datas são opcionais, fazem parte do período e "
					+ "são dias no fuso da oficina (America/Sao_Paulo); sem nenhuma, a média é de todas as OS "
					+ "executadas.")
	@ApiResponse(responseCode = "200",
			description = "Tempo médio e quantidade de OS. Sem nenhuma OS no período, a média vem nula e a quantidade, "
					+ "zero.")
	@ApiResponse(responseCode = "400", description = "Data em formato inválido.", content = @Content(
			mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
	@ApiResponse(responseCode = "422", description = "Data inicial depois da data final.", content = @Content(
			mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
	public AverageExecutionTimeResponseModel calculateAverageExecutionTime(
			@Parameter(description = "Primeiro dia do período (AAAA-MM-DD).", example = "2026-12-01")
			@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
			@Parameter(description = "Último dia do período (AAAA-MM-DD).", example = "2026-12-31")
			@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate) {
		return ServiceOrderMapper.toResponse(executionApplication.calculateAverageExecutionTime(
				ServiceOrderMapper.toCalculateAverageExecutionTimeCommand(startDate, endDate)));
	}

	@GetMapping("/{id}")
	@Operation(summary = "Mostra o detalhe de uma OS",
			description = "A OS inteira: os serviços solicitados e não solicitados, as peças/insumos, o orçamento e o "
					+ "histórico de status.")
	@ApiResponse(responseCode = "200", description = "Detalhe da OS.")
	@ApiResponse(responseCode = "404", description = "OS não encontrada.", content = @Content(
			mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
	public ServiceOrderResponseModel viewServiceOrderDetails(@PathVariable UUID id) {
		return ServiceOrderMapper.toResponse(
				serviceOrderApplication.viewServiceOrderDetails(ServiceOrderMapper.toViewDetailsCommand(id)));
	}

	@PostMapping("/{id}/requested-repair-jobs")
	@Operation(summary = "Adiciona à OS um serviço solicitado pelo cliente",
			description = ADD_REPAIR_JOB_DESCRIPTION + " O serviço fica marcado como pedido pelo cliente.")
	@ApiResponse(responseCode = "200", description = "Serviço adicionado; devolve a OS com os serviços.")
	@ApiResponse(responseCode = "400", description = "Campos ausentes ou inválidos.", content = @Content(
			mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
	@ApiResponse(responseCode = "404", description = ADD_REPAIR_JOB_NOT_FOUND, content = @Content(
			mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
	@ApiResponse(responseCode = "409", description = ADD_REPAIR_JOB_CONFLICT, content = @Content(
			mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
	@ApiResponse(responseCode = "422", description = ADD_REPAIR_JOB_RULE_VIOLATED, content = @Content(
			mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
	public ServiceOrderResponseModel addRequestedRepairJob(@PathVariable UUID id,
			@Valid @RequestBody AddRepairJobRequestModel request, @Parameter(hidden = true) @AuthenticationPrincipal Jwt jwt) {
		return ServiceOrderMapper.toResponse(diagnosisApplication
			.addRequestedRepairJob(ServiceOrderMapper.toAddRequestedRepairJobCommand(id, request, employeeId(jwt))));
	}

	@PostMapping("/{id}/unrequested-repair-jobs")
	@Operation(summary = "Adiciona à OS um serviço não solicitado pelo cliente",
			description = ADD_REPAIR_JOB_DESCRIPTION
					+ " O serviço fica marcado como encontrado pelo mecânico, sem o cliente ter pedido.")
	@ApiResponse(responseCode = "200", description = "Serviço adicionado; devolve a OS com os serviços.")
	@ApiResponse(responseCode = "400", description = "Campos ausentes ou inválidos.", content = @Content(
			mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
	@ApiResponse(responseCode = "404", description = ADD_REPAIR_JOB_NOT_FOUND, content = @Content(
			mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
	@ApiResponse(responseCode = "409", description = ADD_REPAIR_JOB_CONFLICT, content = @Content(
			mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
	@ApiResponse(responseCode = "422", description = ADD_REPAIR_JOB_RULE_VIOLATED, content = @Content(
			mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
	public ServiceOrderResponseModel addUnrequestedRepairJob(@PathVariable UUID id,
			@Valid @RequestBody AddRepairJobRequestModel request, @Parameter(hidden = true) @AuthenticationPrincipal Jwt jwt) {
		return ServiceOrderMapper.toResponse(diagnosisApplication.addUnrequestedRepairJob(
				ServiceOrderMapper.toAddUnrequestedRepairJobCommand(id, request, employeeId(jwt))));
	}

	@PostMapping("/{id}/inventory-items")
	@Operation(summary = "Adiciona à OS uma peça ou insumo do estoque, reservando-o",
			description = "Só até o fim do diagnóstico (OS RECEIVED ou IN_DIAGNOSIS). Apenas reserva o item (ADR-0009): "
					+ "a quantidade reservada do item aumenta e a quantidade em mãos não muda; é preciso haver "
					+ "disponível suficiente. Itens com unidade UNIT só aceitam quantidades inteiras. Se o item já está "
					+ "na OS, a quantidade soma à reserva existente. Numa OS RECEIVED, a inclusão inicia o diagnóstico: "
					+ "o status muda para IN_DIAGNOSIS e o funcionário do token passa a ser o mecânico responsável "
					+ "(ADR-0022). A OS e o estoque são gravados na mesma transação (ADR-0024).")
	@ApiResponse(responseCode = "200", description = "Item reservado; devolve a OS com as peças/insumos.")
	@ApiResponse(responseCode = "400", description = "Campos ausentes ou inválidos.", content = @Content(
			mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
	@ApiResponse(responseCode = "404", description = "OS ou peça/insumo não encontrada.", content = @Content(
			mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
	@ApiResponse(responseCode = "409", description = "A OS ou o item foi alterado por outra operação ao mesmo tempo.",
			content = @Content(mediaType = "application/problem+json",
					schema = @Schema(implementation = ProblemDetail.class)))
	@ApiResponse(responseCode = "422",
			description = "OS depois do fim do diagnóstico, estoque insuficiente ou quantidade fracionada de um item "
					+ "controlado por unidade. Na falta de estoque nada é reservado, e o corpo traz também "
					+ "inventoryItemId, requestedQuantity (quantidade solicitada) e availableQuantity (quantidade "
					+ "disponível)." + INVALID_TRANSITION_NOTE,
			content = @Content(mediaType = "application/problem+json",
					schema = @Schema(implementation = ProblemDetail.class)))
	public ServiceOrderResponseModel addInventoryItem(@PathVariable UUID id,
			@Valid @RequestBody AddInventoryItemRequestModel request,
			@Parameter(hidden = true) @AuthenticationPrincipal Jwt jwt) {
		return ServiceOrderMapper.toResponse(diagnosisApplication
			.addInventoryItem(ServiceOrderMapper.toAddInventoryItemCommand(id, request, employeeId(jwt))));
	}

	@PostMapping("/{id}/diagnosis/finish")
	@Operation(summary = "Finaliza o diagnóstico da OS e gera o orçamento",
			description = "Só numa OS IN_DIAGNOSIS. O status muda para AWAITING_APPROVAL e o orçamento é gerado no "
					+ "mesmo passo, com a situação PENDING: o total dos serviços (preço × quantidade), o das "
					+ "peças/insumos (preço × quantidade reservada) e o valor total. Os preços são os gravados em cada "
					+ "item quando ele entrou na OS, não os atuais do catálogo ou do estoque (ADR-0025). Depois disso "
					+ "nenhum item entra mais na OS. Com a OS gravada, o orçamento é enviado ao e-mail do cliente, com "
					+ "links de aprovar e reprovar que levam um token de uso único (ADR-0026). Se o envio falhar, o "
					+ "diagnóstico continua finalizado e quoteEmailSent vem falso.")
	@ApiResponse(responseCode = "200",
			description = "Diagnóstico finalizado; devolve a OS com o orçamento e se o e-mail foi enviado.")
	@ApiResponse(responseCode = "404", description = "OS, ou o cliente ou o veículo dela, não encontrado.",
			content = @Content(mediaType = "application/problem+json",
					schema = @Schema(implementation = ProblemDetail.class)))
	@ApiResponse(responseCode = "409", description = "A OS foi alterada por outra operação ao mesmo tempo.",
			content = @Content(mediaType = "application/problem+json",
					schema = @Schema(implementation = ProblemDetail.class)))
	@ApiResponse(responseCode = "422",
			description = "Diagnóstico ainda não iniciado (OS RECEIVED, sem itens) ou já finalizado."
					+ INVALID_TRANSITION_NOTE,
			content = @Content(mediaType = "application/problem+json",
					schema = @Schema(implementation = ProblemDetail.class)))
	public FinishDiagnosisResponseModel finishDiagnosis(@PathVariable UUID id,
			@Parameter(hidden = true) @AuthenticationPrincipal Jwt jwt) {
		return ServiceOrderMapper.toResponse(diagnosisApplication
			.finishDiagnosis(ServiceOrderMapper.toFinishDiagnosisCommand(id, employeeId(jwt))));
	}

	@PostMapping("/{id}/execution/start")
	@Operation(summary = "Inicia a execução do serviço da OS",
			description = "Só numa OS AWAITING_APPROVAL com o orçamento aprovado pelo cliente. O status muda para "
					+ "IN_PROGRESS e o início da execução é registrado, para o tempo médio de execução. As "
					+ "peças/insumos continuam reservados.")
	@ApiResponse(responseCode = "200", description = "Execução iniciada; devolve a OS em execução.")
	@ApiResponse(responseCode = "404", description = "OS não encontrada.", content = @Content(
			mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
	@ApiResponse(responseCode = "409", description = "A OS foi alterada por outra operação ao mesmo tempo.",
			content = @Content(mediaType = "application/problem+json",
					schema = @Schema(implementation = ProblemDetail.class)))
	@ApiResponse(responseCode = "422",
			description = "Diagnóstico ainda não finalizado, orçamento ainda não aprovado, execução já iniciada ou OS "
					+ "já finalizada." + INVALID_TRANSITION_NOTE,
			content = @Content(mediaType = "application/problem+json",
					schema = @Schema(implementation = ProblemDetail.class)))
	public ServiceOrderResponseModel startExecution(@PathVariable UUID id,
			@Parameter(hidden = true) @AuthenticationPrincipal Jwt jwt) {
		return ServiceOrderMapper.toResponse(executionApplication
			.startExecution(ServiceOrderMapper.toStartExecutionCommand(id, employeeId(jwt))));
	}

	@PostMapping("/{id}/inventory-items/{inventoryItemId}/usage")
	@Operation(summary = "Registra o uso de uma peça ou insumo reservado, com a baixa no estoque",
			description = "Só numa OS IN_PROGRESS e para um item ainda RESERVED nela (ADR-0009). O item fica USED com a "
					+ "quantidade usada, no máximo a reservada. No estoque, a quantidade em mãos diminui o que foi usado, "
					+ "e a reserva inteira do item nesta OS é encerrada: a sobra volta ao disponível. O orçamento "
					+ "aprovado e o status da OS não mudam. A OS e o estoque são gravados na mesma transação (ADR-0024).")
	@ApiResponse(responseCode = "200", description = "Uso registrado; devolve a OS com as peças/insumos.")
	@ApiResponse(responseCode = "400", description = "Quantidade ausente ou inválida.", content = @Content(
			mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
	@ApiResponse(responseCode = "404", description = RESOLVE_INVENTORY_ITEM_NOT_FOUND, content = @Content(
			mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
	@ApiResponse(responseCode = "409", description = RESOLVE_INVENTORY_ITEM_CONFLICT, content = @Content(
			mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
	@ApiResponse(responseCode = "422",
			description = "OS fora da execução, item já utilizado ou liberado, quantidade maior que a reservada ou "
					+ "fracionada num item controlado por unidade." + INVALID_TRANSITION_NOTE,
			content = @Content(mediaType = "application/problem+json",
					schema = @Schema(implementation = ProblemDetail.class)))
	public ServiceOrderResponseModel useInventoryItem(@PathVariable UUID id,
			@Parameter(description = "Identificador da peça ou insumo no estoque.") @PathVariable UUID inventoryItemId,
			@Valid @RequestBody UseInventoryItemRequestModel request,
			@Parameter(hidden = true) @AuthenticationPrincipal Jwt jwt) {
		return ServiceOrderMapper.toResponse(executionApplication.useInventoryItem(
				ServiceOrderMapper.toUseInventoryItemCommand(id, inventoryItemId, request, employeeId(jwt))));
	}

	@PostMapping("/{id}/inventory-items/{inventoryItemId}/release")
	@Operation(summary = "Libera a reserva de uma peça ou insumo que não será usado",
			description = "Só numa OS IN_PROGRESS e para um item ainda RESERVED nela (ADR-0009). O item fica RELEASED e "
					+ "a quantidade reservada volta ao disponível do estoque; a quantidade em mãos não muda. O orçamento "
					+ "aprovado e o status da OS não mudam. A OS e o estoque são gravados na mesma transação (ADR-0024).")
	@ApiResponse(responseCode = "200", description = "Reserva liberada; devolve a OS com as peças/insumos.")
	@ApiResponse(responseCode = "404", description = RESOLVE_INVENTORY_ITEM_NOT_FOUND, content = @Content(
			mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
	@ApiResponse(responseCode = "409", description = RESOLVE_INVENTORY_ITEM_CONFLICT, content = @Content(
			mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
	@ApiResponse(responseCode = "422",
			description = "OS fora da execução, ou item já utilizado ou liberado." + INVALID_TRANSITION_NOTE,
			content = @Content(mediaType = "application/problem+json",
					schema = @Schema(implementation = ProblemDetail.class)))
	public ServiceOrderResponseModel releaseInventoryItemReservation(@PathVariable UUID id,
			@Parameter(description = "Identificador da peça ou insumo no estoque.") @PathVariable UUID inventoryItemId,
			@Parameter(hidden = true) @AuthenticationPrincipal Jwt jwt) {
		return ServiceOrderMapper.toResponse(executionApplication.releaseInventoryItemReservation(
				ServiceOrderMapper.toReleaseInventoryItemReservationCommand(id, inventoryItemId, employeeId(jwt))));
	}

	@PostMapping("/{id}/execution/finish")
	@Operation(summary = "Finaliza a execução do serviço da OS e avisa o cliente",
			description = "Só numa OS IN_PROGRESS. O status muda para FINISHED, e o fim da execução e a finalização "
					+ "são registrados. As peças/insumos ainda reservados não foram usados: as reservas são liberadas "
					+ "no estoque na mesma transação (ADR-0028). Com a OS gravada, o cliente recebe por e-mail o aviso "
					+ "de que o veículo pode ser retirado; se o envio falhar, a OS continua finalizada e "
					+ "finishedOrderEmailSent vem falso.")
	@ApiResponse(responseCode = "200",
			description = "Execução finalizada; devolve a OS finalizada e se o e-mail foi enviado.")
	@ApiResponse(responseCode = "404",
			description = "OS, uma peça/insumo reservada nela, ou o cliente ou o veículo dela, não encontrado.",
			content = @Content(mediaType = "application/problem+json",
					schema = @Schema(implementation = ProblemDetail.class)))
	@ApiResponse(responseCode = "409", description = "A OS ou um item foi alterado por outra operação ao mesmo tempo.",
			content = @Content(mediaType = "application/problem+json",
					schema = @Schema(implementation = ProblemDetail.class)))
	@ApiResponse(responseCode = "422",
			description = "Execução ainda não iniciada ou OS já finalizada." + INVALID_TRANSITION_NOTE,
			content = @Content(mediaType = "application/problem+json",
					schema = @Schema(implementation = ProblemDetail.class)))
	public FinishExecutionResponseModel finishExecution(@PathVariable UUID id,
			@Parameter(hidden = true) @AuthenticationPrincipal Jwt jwt) {
		return ServiceOrderMapper.toResponse(executionApplication
			.finishExecution(ServiceOrderMapper.toFinishExecutionCommand(id, employeeId(jwt))));
	}

	@PostMapping("/{id}/delivery")
	@Operation(summary = "Registra a entrega do veículo ao cliente",
			description = "Só numa OS FINISHED, pelo serviço concluído ou pelo orçamento reprovado. O status muda "
					+ "para DELIVERED, o final, e a data da entrega é registrada. Depois disso o veículo pode ter uma "
					+ "OS nova.")
	@ApiResponse(responseCode = "200", description = "Entrega registrada; devolve a OS entregue.")
	@ApiResponse(responseCode = "404", description = "OS não encontrada.", content = @Content(
			mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
	@ApiResponse(responseCode = "409", description = "A OS foi alterada por outra operação ao mesmo tempo.",
			content = @Content(mediaType = "application/problem+json",
					schema = @Schema(implementation = ProblemDetail.class)))
	@ApiResponse(responseCode = "422",
			description = "OS ainda não finalizada ou veículo já entregue." + INVALID_TRANSITION_NOTE,
			content = @Content(mediaType = "application/problem+json",
					schema = @Schema(implementation = ProblemDetail.class)))
	public ServiceOrderResponseModel deliverVehicle(@PathVariable UUID id,
			@Parameter(hidden = true) @AuthenticationPrincipal Jwt jwt) {
		return ServiceOrderMapper.toResponse(serviceOrderApplication
			.deliverVehicle(ServiceOrderMapper.toDeliverVehicleCommand(id, employeeId(jwt))));
	}

	/** O funcionário que executa o comando: o {@code sub} do token é o id dele (ADR-0008). */
	private static UUID employeeId(Jwt jwt) {
		return UUID.fromString(jwt.getSubject());
	}

}
