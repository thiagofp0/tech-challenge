package com.techchallenge.autorepair.infrastructure.mappers;

import java.util.UUID;

import com.techchallenge.autorepair.core.domain.base.query.pagination.Pagination;
import com.techchallenge.autorepair.core.domain.commands.repairjob.ActivateRepairJobCommand;
import com.techchallenge.autorepair.core.domain.commands.repairjob.ChangeRepairJobDetailsCommand;
import com.techchallenge.autorepair.core.domain.commands.repairjob.DeleteRepairJobCommand;
import com.techchallenge.autorepair.core.domain.commands.repairjob.RegisterRepairJobCommand;
import com.techchallenge.autorepair.core.domain.commands.repairjob.SearchRepairJobsCommand;
import com.techchallenge.autorepair.core.domain.commands.repairjob.ViewRepairJobDetailsCommand;
import com.techchallenge.autorepair.core.domain.entities.RepairJob;
import com.techchallenge.autorepair.core.domain.valueobjects.Money;
import com.techchallenge.autorepair.infrastructure.dto.api.requestmodel.RepairJobDetailsRequestModel;
import com.techchallenge.autorepair.infrastructure.dto.api.responsemodel.MoneyResponseModel;
import com.techchallenge.autorepair.infrastructure.dto.api.responsemodel.RepairJobResponseModel;
import com.techchallenge.autorepair.infrastructure.dto.database.RepairJobDbModel;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;

/**
 * Conversões do serviço do catálogo: o corpo e os parâmetros das requisições viram os
 * comandos do core (ADR-0017), o {@link RepairJob} vira o corpo da resposta, e a linha de
 * {@code repair_job} vira o {@link RepairJob}, que valida o estado ao ser construído. O
 * preço é sempre em reais por enquanto (ADR-0015).
 */
@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class RepairJobMapper {

	public static RegisterRepairJobCommand toRegisterCommand(RepairJobDetailsRequestModel request) {
		return new RegisterRepairJobCommand(request.name(), request.description(), Money.of(request.price()));
	}

	public static ChangeRepairJobDetailsCommand toChangeDetailsCommand(UUID id, RepairJobDetailsRequestModel request) {
		return new ChangeRepairJobDetailsCommand(id, request.name(), request.description(),
				Money.of(request.price()));
	}

	public static ViewRepairJobDetailsCommand toViewDetailsCommand(UUID id) {
		return new ViewRepairJobDetailsCommand(id);
	}

	public static DeleteRepairJobCommand toDeleteCommand(UUID id) {
		return new DeleteRepairJobCommand(id);
	}

	public static ActivateRepairJobCommand toActivateCommand(UUID id) {
		return new ActivateRepairJobCommand(id);
	}

	public static SearchRepairJobsCommand toSearchCommand(String name, Boolean active, int page, int size) {
		return new SearchRepairJobsCommand(name, active, new Pagination(page, size));
	}

	public static RepairJobResponseModel toResponse(RepairJob repairJob) {
		Money price = repairJob.getPrice();
		return new RepairJobResponseModel(repairJob.getId(), repairJob.getName(), repairJob.getDescription(),
				new MoneyResponseModel(price.amount(), price.currency().getCurrencyCode()), repairJob.isActive());
	}

	public static RepairJob toDomain(RepairJobDbModel row) {
		return new RepairJob(row.id(), row.name(), row.description(), Money.of(row.price()), row.active(),
				row.version());
	}

}
