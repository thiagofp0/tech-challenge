package com.techchallenge.autorepair.infrastructure.controllers;

import java.net.URI;
import java.util.UUID;

import com.techchallenge.autorepair.core.application.InventoryItemApplication;
import com.techchallenge.autorepair.core.domain.base.query.pagination.Pagination;
import com.techchallenge.autorepair.core.domain.entities.InventoryItem;
import com.techchallenge.autorepair.core.domain.enums.InventoryItemType;
import com.techchallenge.autorepair.infrastructure.dto.api.requestmodel.AddStockRequestModel;
import com.techchallenge.autorepair.infrastructure.dto.api.requestmodel.InventoryItemDetailsRequestModel;
import com.techchallenge.autorepair.infrastructure.dto.api.responsemodel.InventoryItemResponseModel;
import com.techchallenge.autorepair.infrastructure.dto.api.responsemodel.PageResponseModel;
import com.techchallenge.autorepair.infrastructure.mappers.InventoryItemMapper;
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
 * Peças e insumos (fluxo 3 do Event Storming): cadastro, entrada de estoque, listagem,
 * detalhes, edição e exclusão. Exige o JWT das APIs administrativas (ADR-0008).
 * <p>
 * Cada endpoint converte a requisição no comando do core pelo
 * {@link InventoryItemMapper} antes de chamar a {@link InventoryItemApplication}
 * (ADR-0017). Os erros saem como {@link ProblemDetail} (ADR-0011).
 */
@RestController
@RequestMapping(InventoryItemController.PATH)
@Tag(name = "Peças e insumos", description = "Cadastro e estoque de peças e insumos.")
@ApiResponse(responseCode = "401", description = "Token ausente, inválido ou expirado.",
		content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
public class InventoryItemController {

	public static final String PATH = "/inventory-items";

	private final InventoryItemApplication inventoryItemApplication;

	public InventoryItemController(InventoryItemApplication inventoryItemApplication) {
		this.inventoryItemApplication = inventoryItemApplication;
	}

	@PostMapping
	@Operation(summary = "Cadastra uma nova peça ou insumo",
			description = "O item nasce sem estoque: as unidades entram pela entrada de estoque.")
	@ApiResponse(responseCode = "201", description = "Item cadastrado. O cabeçalho Location aponta para ele.")
	@ApiResponse(responseCode = "400", description = "Campos ausentes ou inválidos.", content = @Content(
			mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
	@ApiResponse(responseCode = "422", description = "Já existe um item com este nome.", content = @Content(
			mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
	public ResponseEntity<InventoryItemResponseModel> registerInventoryItem(
			@Valid @RequestBody InventoryItemDetailsRequestModel request) {
		InventoryItem item = inventoryItemApplication
			.registerInventoryItem(InventoryItemMapper.toRegisterCommand(request));
		return ResponseEntity.created(URI.create(PATH + "/" + item.getId())).body(InventoryItemMapper.toResponse(item));
	}

	@GetMapping
	@Operation(summary = "Lista as peças e insumos cadastrados",
			description = "Ordenados por nome, com filtros opcionais por tipo e por trecho do nome (sem diferenciar "
					+ "maiúsculas).")
	@ApiResponse(responseCode = "200", description = "Página da listagem.")
	@ApiResponse(responseCode = "400", description = "Filtro ou paginação inválidos.", content = @Content(
			mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
	public PageResponseModel<InventoryItemResponseModel> searchInventoryItems(
			@Parameter(description = "Filtra pelo tipo.") @RequestParam(required = false) InventoryItemType type,
			@Parameter(description = "Trecho do nome.") @RequestParam(required = false) @Size(max = 120) String name,
			@Parameter(description = "Página, a partir de 0.") @RequestParam(defaultValue = "0") @Min(0) int page,
			@Parameter(description = "Itens por página (1 a 100).")
			@RequestParam(defaultValue = "" + Pagination.DEFAULT_SIZE) @Min(1) @Max(Pagination.MAX_SIZE) int size) {
		return PageMapper.toResponse(
				inventoryItemApplication
					.searchInventoryItems(InventoryItemMapper.toSearchCommand(type, name, page, size)),
				InventoryItemMapper::toResponse);
	}

	@GetMapping("/{id}")
	@Operation(summary = "Mostra os detalhes de uma peça ou insumo")
	@ApiResponse(responseCode = "200", description = "Detalhes do item, com as quantidades em mãos, reservada e "
			+ "disponível.")
	@ApiResponse(responseCode = "404", description = "Item não encontrado.", content = @Content(
			mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
	public InventoryItemResponseModel viewInventoryItemDetails(@PathVariable UUID id) {
		return InventoryItemMapper.toResponse(
				inventoryItemApplication.viewInventoryItemDetails(InventoryItemMapper.toViewDetailsCommand(id)));
	}

	@PutMapping("/{id}")
	@Operation(summary = "Altera os detalhes de uma peça ou insumo",
			description = "As quantidades não mudam por aqui. A unidade de medida só pode mudar quando o item não "
					+ "tem quantidade em mãos nem reservada.")
	@ApiResponse(responseCode = "200", description = "Item alterado.")
	@ApiResponse(responseCode = "400", description = "Campos ausentes ou inválidos.", content = @Content(
			mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
	@ApiResponse(responseCode = "404", description = "Item não encontrado.", content = @Content(
			mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
	@ApiResponse(responseCode = "409", description = "O item foi alterado por outra operação ao mesmo tempo.",
			content = @Content(mediaType = "application/problem+json",
					schema = @Schema(implementation = ProblemDetail.class)))
	@ApiResponse(responseCode = "422",
			description = "Nome já usado por outro item, ou troca de unidade de um item com saldo.", content = @Content(
					mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
	public InventoryItemResponseModel changeInventoryItemDetails(@PathVariable UUID id,
			@Valid @RequestBody InventoryItemDetailsRequestModel request) {
		return InventoryItemMapper.toResponse(inventoryItemApplication
			.changeInventoryItemDetails(InventoryItemMapper.toChangeDetailsCommand(id, request)));
	}

	@PostMapping("/{id}/stock-entries")
	@Operation(summary = "Adiciona exemplares de uma peça ou insumo ao estoque",
			description = "Aumenta a quantidade em mãos. Itens com unidade UNIT só aceitam quantidades inteiras.")
	@ApiResponse(responseCode = "200", description = "Estoque atualizado; devolve o item com as novas quantidades.")
	@ApiResponse(responseCode = "400", description = "Quantidade ausente ou inválida.", content = @Content(
			mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
	@ApiResponse(responseCode = "404", description = "Item não encontrado.", content = @Content(
			mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
	@ApiResponse(responseCode = "409", description = "O item foi alterado por outra operação ao mesmo tempo.",
			content = @Content(mediaType = "application/problem+json",
					schema = @Schema(implementation = ProblemDetail.class)))
	@ApiResponse(responseCode = "422",
			description = "Quantidade fracionada num item controlado por unidade, ou acima do limite.",
			content = @Content(mediaType = "application/problem+json",
					schema = @Schema(implementation = ProblemDetail.class)))
	public InventoryItemResponseModel addStock(@PathVariable UUID id, @Valid @RequestBody AddStockRequestModel request) {
		return InventoryItemMapper
			.toResponse(inventoryItemApplication.addStock(InventoryItemMapper.toAddStockCommand(id, request)));
	}

	@DeleteMapping("/{id}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	@Operation(summary = "Exclui o cadastro de uma peça ou insumo",
			description = "Proibido quando o item tem quantidade reservada ou aparece em alguma OS (ADR-0009).")
	@ApiResponse(responseCode = "204", description = "Item excluído.")
	@ApiResponse(responseCode = "404", description = "Item não encontrado.", content = @Content(
			mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
	@ApiResponse(responseCode = "409", description = "O item foi alterado por outra operação ao mesmo tempo.",
			content = @Content(mediaType = "application/problem+json",
					schema = @Schema(implementation = ProblemDetail.class)))
	@ApiResponse(responseCode = "422", description = "O item tem reserva ou aparece em alguma OS.", content = @Content(
			mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
	public void deleteInventoryItem(@PathVariable UUID id) {
		inventoryItemApplication.deleteInventoryItem(InventoryItemMapper.toDeleteCommand(id));
	}

}
