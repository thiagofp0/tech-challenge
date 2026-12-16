package com.techchallenge.autorepair.core.application;

import java.util.UUID;

import com.techchallenge.autorepair.core.domain.base.query.pagination.Page;
import com.techchallenge.autorepair.core.domain.commands.repairjob.ActivateRepairJobCommand;
import com.techchallenge.autorepair.core.domain.commands.repairjob.ChangeRepairJobDetailsCommand;
import com.techchallenge.autorepair.core.domain.commands.repairjob.DeleteRepairJobCommand;
import com.techchallenge.autorepair.core.domain.commands.repairjob.RegisterRepairJobCommand;
import com.techchallenge.autorepair.core.domain.commands.repairjob.SearchRepairJobsCommand;
import com.techchallenge.autorepair.core.domain.commands.repairjob.ViewRepairJobDetailsCommand;
import com.techchallenge.autorepair.core.domain.entities.RepairJob;
import com.techchallenge.autorepair.core.domain.exceptions.DomainException;
import com.techchallenge.autorepair.core.domain.exceptions.NotFoundException;
import com.techchallenge.autorepair.core.services.RepairJobService;

/**
 * Casos de uso do catálogo de serviços (requisito do enunciado, fora dos fluxos do Event
 * Storming).
 * <p>
 * Recebe os comandos já válidos (ADR-0017) e confere as regras que dependem dos dados
 * gravados: o serviço existe, o nome é único (contando os inativos) e um serviço que já
 * aparece em alguma OS não é excluído, e sim inativado, para as OS continuarem apontando
 * para ele (docs/modelo-de-dados.md). Como a entidade não tem operações (ADR-0019), cada
 * mudança cria uma nova instância com o estado resultante, que o construtor do
 * {@link RepairJob} revalida. Buscar e gravar fica com o {@link RepairJobService}.
 */
public class RepairJobApplication {

	static final String NOT_FOUND_MESSAGE = "Serviço não encontrado.";

	private final RepairJobService repairJobService;

	public RepairJobApplication(RepairJobService repairJobService) {
		this.repairJobService = repairJobService;
	}

	/** "Cadastra serviço no catálogo": o serviço nasce ativo. */
	public RepairJob registerRepairJob(RegisterRepairJobCommand command) {
		requireNameNotTaken(command.name(), null);
		return repairJobService.save(RepairJob.register(command.name(), command.description(), command.price()));
	}

	/** "Visualiza os detalhes do serviço". */
	public RepairJob viewRepairJobDetails(ViewRepairJobDetailsCommand command) {
		return findExisting(command.repairJobId());
	}

	/** "Identifica o serviço no catálogo", na "Listagem do catálogo de serviços". */
	public Page<RepairJob> searchRepairJobs(SearchRepairJobsCommand command) {
		return repairJobService.search(command.nameContains(), command.active(), command.pagination());
	}

	/**
	 * "Altera os detalhes do serviço": nome, descrição e preço. A situação não muda. O
	 * novo preço vale só para as próximas OS: as que já têm o serviço guardam o preço do
	 * momento em que ele foi adicionado.
	 */
	public RepairJob changeRepairJobDetails(ChangeRepairJobDetailsCommand command) {
		RepairJob repairJob = findExisting(command.repairJobId());
		requireNameNotTaken(command.name(), repairJob.getId());
		return repairJobService.save(new RepairJob(repairJob.getId(), command.name(), command.description(),
				command.price(), repairJob.isActive(), repairJob.getVersion()));
	}

	/**
	 * "Exclui o serviço do catálogo". Um serviço que nunca foi usado em OS é excluído; um
	 * que já aparece em alguma OS é inativado, porque as OS continuam apontando para ele.
	 * Excluir um serviço usado que já está inativo não muda nada.
	 */
	public void deleteRepairJob(DeleteRepairJobCommand command) {
		RepairJob repairJob = findExisting(command.repairJobId());
		if (!repairJobService.isUsedInAnyServiceOrder(repairJob.getId())) {
			repairJobService.delete(repairJob);
			return;
		}
		if (repairJob.isActive()) {
			repairJobService.save(withActive(repairJob, false));
		}
	}

	/**
	 * "Reativa o serviço do catálogo": o serviço volta a poder ser adicionado a novas OS.
	 * Reativar um serviço já ativo não muda nada.
	 */
	public RepairJob activateRepairJob(ActivateRepairJobCommand command) {
		RepairJob repairJob = findExisting(command.repairJobId());
		if (repairJob.isActive()) {
			return repairJob;
		}
		return repairJobService.save(withActive(repairJob, true));
	}

	private RepairJob findExisting(UUID id) {
		return repairJobService.findRepairJob(id).orElseThrow(() -> new NotFoundException(NOT_FOUND_MESSAGE));
	}

	/**
	 * O nome é único sem diferenciar maiúsculas, contando os serviços inativos; o próprio
	 * serviço pode manter o nome na edição.
	 */
	private void requireNameNotTaken(String name, UUID currentRepairJobId) {
		repairJobService.findRepairJobIdByName(name)
			.filter(ownerId -> !ownerId.equals(currentRepairJobId))
			.ifPresent(ownerId -> {
				throw new DomainException("Já existe um serviço com o nome \"" + name + "\".");
			});
	}

	private static RepairJob withActive(RepairJob repairJob, boolean active) {
		return new RepairJob(repairJob.getId(), repairJob.getName(), repairJob.getDescription(), repairJob.getPrice(),
				active, repairJob.getVersion());
	}

}
