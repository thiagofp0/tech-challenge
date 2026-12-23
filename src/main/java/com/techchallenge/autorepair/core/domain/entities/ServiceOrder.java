package com.techchallenge.autorepair.core.domain.entities;

import java.time.Instant;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;

import com.techchallenge.autorepair.core.domain.enums.InventoryItemUsageStatus;
import com.techchallenge.autorepair.core.domain.enums.QuoteStatus;
import com.techchallenge.autorepair.core.domain.enums.ServiceOrderStatus;
import com.techchallenge.autorepair.core.domain.exceptions.DomainException;
import com.techchallenge.autorepair.core.domain.valueobjects.Money;
import lombok.AccessLevel;
import lombok.EqualsAndHashCode;
import lombok.Getter;

/**
 * Ordem de serviço, raiz do agregado {@code ServiceOrder}: acompanha o atendimento do
 * recebimento à entrega (fluxo 1 do Event Storming).
 * <p>
 * Contém as entidades internas do agregado, que só existem dentro dela: os serviços
 * incluídos ({@link ServiceOrderRepairJob}, solicitados ou não pelo cliente), as
 * peças/insumos reservados ({@link ServiceOrderInventoryItem}) e o orçamento
 * ({@link Quote}). Cliente, veículo e mecânico são outros agregados, referenciados só pelo
 * id. O cliente é o dono do veículo no dia da abertura: uma transferência posterior do
 * veículo não muda a OS.
 * <p>
 * Imutável e sem operações (ADR-0019). O construtor valida o agregado inteiro em
 * qualquer status, para que nenhum estado incoerente seja representável:
 * <ul>
 * <li>{@code RECEIVED}: sem mecânico, sem itens e sem orçamento;</li>
 * <li>a partir de {@code IN_DIAGNOSIS}: mecânico e início do diagnóstico;</li>
 * <li>a partir de {@code AWAITING_APPROVAL}: fim do diagnóstico e orçamento, com os totais
 * batendo com os serviços e as peças/insumos;</li>
 * <li>{@code IN_PROGRESS}: orçamento aprovado e execução iniciada, ainda sem fim;</li>
 * <li>{@code FINISHED} e {@code DELIVERED}: orçamento decidido; se aprovado, com início e
 * fim da execução; se reprovado, sem execução e com todas as reservas liberadas;</li>
 * <li>{@code DELIVERED}: data da entrega;</li>
 * <li>as datas dos marcos estão em ordem cronológica, e cada uma só existe a partir do
 * status em que é registrada;</li>
 * <li>as peças/insumos ficam reservados até o cliente decidir o orçamento, e só são
 * utilizados com o orçamento aprovado e a execução iniciada (ADR-0009); a partir de
 * {@code FINISHED}, nenhuma continua reservada: cada uma foi utilizada ou liberada
 * (ADR-0028);</li>
 * <li>o mesmo serviço do catálogo ou a mesma peça/insumo não aparece duas vezes;</li>
 * <li>o histórico de status ({@link ServiceOrderStatusChange}, issue #35) tem uma linha
 * para cada status que a OS já alcançou, na ordem do fluxo, terminando no status atual;
 * cada linha parte do status da anterior e tem a data do marco do status a que leva; o
 * funcionário que causou a transição só falta na finalização pela reprovação do
 * orçamento, que vem do cliente.</li>
 * </ul>
 * As transições entre os status são das políticas, aplicadas pela Application, que cria a
 * nova instância (ADR-0006, ADR-0019).
 * <p>
 * {@code version} é o controle de concorrência do agregado (lock otimista): nulo numa OS
 * recém-aberta, preenchido quando a OS vem do armazenamento.
 */
@Getter
@EqualsAndHashCode(onlyExplicitlyIncluded = true)
public class ServiceOrder {

	/** Tamanho máximo das observações (o relato do cliente na abertura). */
	public static final int NOTES_MAX_LENGTH = 2000;

	@EqualsAndHashCode.Include
	private final UUID id;
	private final UUID customerId;
	private final UUID vehicleId;
	private final UUID mechanicId;
	private final ServiceOrderStatus status;
	private final String notes;
	private final Instant openedAt;
	private final Instant diagnosisStartedAt;
	private final Instant diagnosisFinishedAt;
	private final Instant executionStartedAt;
	private final Instant executionFinishedAt;
	private final Instant finishedAt;
	private final Instant deliveredAt;
	private final List<ServiceOrderRepairJob> repairJobs;
	private final List<ServiceOrderInventoryItem> inventoryItems;
	@Getter(AccessLevel.NONE)
	private final Quote quote;
	/** Histórico de status, na ordem do fluxo: da abertura até o status atual. */
	private final List<ServiceOrderStatusChange> statusHistory;
	private final Long version;

	public ServiceOrder(UUID id, UUID customerId, UUID vehicleId, UUID mechanicId, ServiceOrderStatus status,
			String notes, Instant openedAt, Instant diagnosisStartedAt, Instant diagnosisFinishedAt,
			Instant executionStartedAt, Instant executionFinishedAt, Instant finishedAt, Instant deliveredAt,
			List<ServiceOrderRepairJob> repairJobs, List<ServiceOrderInventoryItem> inventoryItems, Quote quote,
			List<ServiceOrderStatusChange> statusHistory, Long version) {
		if (id == null) {
			throw new DomainException("O identificador da OS é obrigatório.");
		}
		this.id = id;
		if (customerId == null) {
			throw new DomainException("O cliente da OS é obrigatório.");
		}
		this.customerId = customerId;
		if (vehicleId == null) {
			throw new DomainException("O veículo da OS é obrigatório.");
		}
		this.vehicleId = vehicleId;
		if (status == null) {
			throw new DomainException("O status da OS é obrigatório.");
		}
		this.status = status;
		this.mechanicId = requireMechanic(mechanicId, status);
		this.notes = requireNotes(notes);
		if (openedAt == null) {
			throw new DomainException("A data de abertura da OS é obrigatória.");
		}
		this.openedAt = openedAt;
		this.repairJobs = requireRepairJobs(repairJobs, status);
		this.inventoryItems = requireInventoryItems(inventoryItems, status);
		this.quote = requireQuote(quote, id, status, this.repairJobs, this.inventoryItems);
		boolean executed = this.quote != null && this.quote.getStatus() == QuoteStatus.APPROVED
				&& status.isAtOrAfter(ServiceOrderStatus.IN_PROGRESS);
		this.diagnosisStartedAt = requireMilestone(diagnosisStartedAt,
				status.isAtOrAfter(ServiceOrderStatus.IN_DIAGNOSIS), "do início do diagnóstico");
		this.diagnosisFinishedAt = requireMilestone(diagnosisFinishedAt,
				status.isAtOrAfter(ServiceOrderStatus.AWAITING_APPROVAL), "do fim do diagnóstico");
		this.executionStartedAt = requireMilestone(executionStartedAt, executed, "do início da execução");
		this.executionFinishedAt = requireMilestone(executionFinishedAt,
				executed && status.isAtOrAfter(ServiceOrderStatus.FINISHED), "do fim da execução");
		this.finishedAt = requireMilestone(finishedAt, status.isAtOrAfter(ServiceOrderStatus.FINISHED),
				"da finalização");
		this.deliveredAt = requireMilestone(deliveredAt, status == ServiceOrderStatus.DELIVERED, "da entrega");
		requireChronologicalMilestones();
		requireUsageConsistentWithQuote();
		this.statusHistory = requireStatusHistory(statusHistory);
		this.version = version;
	}

	/**
	 * Estado inicial no comando "Inicializa ordem de serviço": id novo, status
	 * {@code RECEIVED} (política "Quando iniciar a OS alterar o status para Recebida"), sem
	 * itens nem orçamento e ainda sem versão. O histórico começa com a abertura, feita por
	 * {@code openedBy}. Só é chamada depois que o cliente e o veículo foram identificados.
	 */
	public static ServiceOrder open(UUID customerId, UUID vehicleId, String notes, Instant openedAt, UUID openedBy) {
		// Sem data de abertura não há transição a montar: o construtor recusa a OS pela data
		List<ServiceOrderStatusChange> history = openedAt == null ? List.of()
				: List.of(ServiceOrderStatusChange.opening(openedAt, openedBy));
		return new ServiceOrder(UUID.randomUUID(), customerId, vehicleId, null, ServiceOrderStatus.RECEIVED, notes,
				openedAt, null, null, null, null, null, null, List.of(), List.of(), null, history, null);
	}

	/** Orçamento da OS, que só existe a partir de {@code AWAITING_APPROVAL}. */
	public Optional<Quote> getQuote() {
		return Optional.ofNullable(quote);
	}

	/** Serviços que o cliente pediu. */
	public List<ServiceOrderRepairJob> getRequestedRepairJobs() {
		return repairJobs.stream().filter(ServiceOrderRepairJob::isRequestedByCustomer).toList();
	}

	/** Serviços que o mecânico encontrou como necessários, sem o cliente ter pedido. */
	public List<ServiceOrderRepairJob> getUnrequestedRepairJobs() {
		return repairJobs.stream().filter(job -> !job.isRequestedByCustomer()).toList();
	}

	/** Observações são opcionais: em branco viram ausentes. */
	private static String requireNotes(String notes) {
		if (notes == null || notes.isBlank()) {
			return null;
		}
		String trimmed = notes.strip();
		if (trimmed.length() > NOTES_MAX_LENGTH) {
			throw new DomainException(
					"As observações da OS devem ter no máximo " + NOTES_MAX_LENGTH + " caracteres.");
		}
		return trimmed;
	}

	private static UUID requireMechanic(UUID mechanicId, ServiceOrderStatus status) {
		if (status == ServiceOrderStatus.RECEIVED) {
			if (mechanicId != null) {
				throw new DomainException("Uma OS recebida ainda não tem mecânico responsável.");
			}
			return null;
		}
		if (mechanicId == null) {
			throw new DomainException("O mecânico responsável é obrigatório a partir do início do diagnóstico.");
		}
		return mechanicId;
	}

	private static List<ServiceOrderRepairJob> requireRepairJobs(List<ServiceOrderRepairJob> repairJobs,
			ServiceOrderStatus status) {
		if (repairJobs == null) {
			throw new DomainException("A lista de serviços da OS é obrigatória.");
		}
		List<ServiceOrderRepairJob> copy = copyWithoutEmptyItems(repairJobs);
		if (status == ServiceOrderStatus.RECEIVED && !copy.isEmpty()) {
			throw new DomainException("Uma OS recebida ainda não tem serviços: eles são incluídos no diagnóstico.");
		}
		requireNoDuplicates(copy, ServiceOrderRepairJob::getId, "O mesmo serviço aparece mais de uma vez na OS.");
		requireNoDuplicates(copy, ServiceOrderRepairJob::getRepairJobId,
				"O mesmo serviço do catálogo aparece mais de uma vez na OS.");
		return copy;
	}

	private static List<ServiceOrderInventoryItem> requireInventoryItems(List<ServiceOrderInventoryItem> items,
			ServiceOrderStatus status) {
		if (items == null) {
			throw new DomainException("A lista de peças/insumos da OS é obrigatória.");
		}
		List<ServiceOrderInventoryItem> copy = copyWithoutEmptyItems(items);
		if (status == ServiceOrderStatus.RECEIVED && !copy.isEmpty()) {
			throw new DomainException(
					"Uma OS recebida ainda não tem peças/insumos: eles são incluídos no diagnóstico.");
		}
		requireNoDuplicates(copy, ServiceOrderInventoryItem::getId, "A mesma peça/insumo aparece mais de uma vez na OS.");
		requireNoDuplicates(copy, ServiceOrderInventoryItem::getInventoryItemId,
				"A mesma peça/insumo do estoque aparece mais de uma vez na OS.");
		return copy;
	}

	/** Cópia só de leitura; recusa itens nulos com uma mensagem de negócio. */
	private static <T> List<T> copyWithoutEmptyItems(List<T> items) {
		if (items.stream().anyMatch(Objects::isNull)) {
			throw new DomainException("A OS não pode ter itens vazios.");
		}
		return List.copyOf(items);
	}

	private static <T> void requireNoDuplicates(List<T> items, Function<T, UUID> key, String message) {
		Set<UUID> seen = new HashSet<>();
		for (T item : items) {
			if (!seen.add(key.apply(item))) {
				throw new DomainException(message);
			}
		}
	}

	private static Quote requireQuote(Quote quote, UUID id, ServiceOrderStatus status,
			List<ServiceOrderRepairJob> repairJobs, List<ServiceOrderInventoryItem> inventoryItems) {
		if (!status.isAtOrAfter(ServiceOrderStatus.AWAITING_APPROVAL)) {
			if (quote != null) {
				throw new DomainException("O orçamento só existe depois do fim do diagnóstico.");
			}
			return null;
		}
		if (quote == null) {
			throw new DomainException("O orçamento é obrigatório a partir do fim do diagnóstico.");
		}
		if (!quote.getServiceOrderId().equals(id)) {
			throw new DomainException("O orçamento pertence a outra OS.");
		}
		Money servicesTotal = repairJobs.stream()
			.map(ServiceOrderRepairJob::getTotalPrice)
			.reduce(Money.zero(quote.getServicesTotal().currency()), Money::plus);
		if (!servicesTotal.equals(quote.getServicesTotal())) {
			throw new DomainException("O total dos serviços do orçamento não confere com os serviços da OS.");
		}
		Money partsTotal = inventoryItems.stream()
			.map(ServiceOrderInventoryItem::getReservedTotalPrice)
			.reduce(Money.zero(quote.getPartsTotal().currency()), Money::plus);
		if (!partsTotal.equals(quote.getPartsTotal())) {
			throw new DomainException("O total das peças/insumos do orçamento não confere com as peças/insumos da OS.");
		}
		if (status == ServiceOrderStatus.IN_PROGRESS && quote.getStatus() != QuoteStatus.APPROVED) {
			throw new DomainException("Uma OS em execução precisa ter o orçamento aprovado.");
		}
		if (status.isAtOrAfter(ServiceOrderStatus.FINISHED) && !quote.isDecided()) {
			throw new DomainException("Uma OS finalizada precisa ter o orçamento aprovado ou reprovado.");
		}
		return quote;
	}

	private static Instant requireMilestone(Instant at, boolean reached, String milestone) {
		if (reached && at == null) {
			throw new DomainException("A data " + milestone + " é obrigatória neste status da OS.");
		}
		if (!reached && at != null) {
			throw new DomainException("A OS não pode ter a data " + milestone + " neste status.");
		}
		return at;
	}

	private void requireChronologicalMilestones() {
		Instant previous = openedAt;
		for (Instant milestone : new Instant[] { diagnosisStartedAt, diagnosisFinishedAt, executionStartedAt,
				executionFinishedAt, finishedAt, deliveredAt }) {
			if (milestone == null) {
				continue;
			}
			if (milestone.isBefore(previous)) {
				throw new DomainException("As datas da OS devem seguir a ordem do fluxo.");
			}
			previous = milestone;
		}
	}

	/**
	 * O histórico confere com o status e os marcos: uma linha por status alcançado (os que
	 * têm a data do marco), em ordem, cada uma partindo da anterior e com a data do marco.
	 * As linhas são guardadas na ordem do fluxo, que não depende da ordem recebida.
	 */
	private List<ServiceOrderStatusChange> requireStatusHistory(List<ServiceOrderStatusChange> history) {
		if (history == null) {
			throw new DomainException("O histórico de status da OS é obrigatório.");
		}
		List<ServiceOrderStatusChange> sorted = copyWithoutEmptyItems(history).stream()
			.sorted(Comparator.comparing(ServiceOrderStatusChange::getToStatus))
			.toList();
		requireNoDuplicates(sorted, ServiceOrderStatusChange::getId,
				"A mesma transição aparece mais de uma vez no histórico de status da OS.");
		List<ServiceOrderStatus> reached = Arrays.stream(ServiceOrderStatus.values())
			.filter(reachedStatus -> milestoneOf(reachedStatus) != null)
			.toList();
		if (!sorted.stream().map(ServiceOrderStatusChange::getToStatus).toList().equals(reached)) {
			throw new DomainException("O histórico de status da OS deve ter uma transição para cada status alcançado.");
		}
		ServiceOrderStatus previous = null;
		for (ServiceOrderStatusChange change : sorted) {
			if (change.getFromStatus() != previous) {
				throw new DomainException("Cada transição do histórico deve partir do status anterior da OS.");
			}
			if (!change.getChangedAt().equals(milestoneOf(change.getToStatus()))) {
				throw new DomainException("A transição para " + change.getToStatus().getDescription()
						+ " deve ter a mesma data do marco desse status na OS.");
			}
			requireChangedBy(change);
			previous = change.getToStatus();
		}
		return sorted;
	}

	/** A data em que a OS alcançou o status, ou nula se ainda não o alcançou. */
	private Instant milestoneOf(ServiceOrderStatus reachedStatus) {
		return switch (reachedStatus) {
			case RECEIVED -> openedAt;
			case IN_DIAGNOSIS -> diagnosisStartedAt;
			case AWAITING_APPROVAL -> diagnosisFinishedAt;
			case IN_PROGRESS -> executionStartedAt;
			case FINISHED -> finishedAt;
			case DELIVERED -> deliveredAt;
		};
	}

	/**
	 * Só a finalização pela reprovação do orçamento vem do cliente, sem funcionário
	 * (ADR-0027); todas as outras transições são comandos de um funcionário. Uma OS que
	 * chegou a Finalizada sempre tem orçamento, já conferido em {@code requireQuote}.
	 */
	private void requireChangedBy(ServiceOrderStatusChange change) {
		boolean byCustomer = change.getToStatus() == ServiceOrderStatus.FINISHED
				&& quote.getStatus() == QuoteStatus.REJECTED;
		if (byCustomer && change.getChangedBy() != null) {
			throw new DomainException(
					"A finalização pela reprovação do orçamento é feita pelo cliente e não tem funcionário.");
		}
		if (!byCustomer && change.getChangedBy() == null) {
			throw new DomainException("O funcionário que levou a OS ao status "
					+ change.getToStatus().getDescription() + " é obrigatório no histórico.");
		}
	}

	private void requireUsageConsistentWithQuote() {
		boolean decided = quote != null && quote.isDecided();
		boolean rejected = decided && quote.getStatus() == QuoteStatus.REJECTED;
		for (ServiceOrderInventoryItem item : inventoryItems) {
			if (!decided && !item.isReserved()) {
				throw new DomainException(
						"As peças/insumos ficam reservados até o cliente decidir o orçamento.");
			}
			if (item.getUsageStatus() == InventoryItemUsageStatus.USED && executionStartedAt == null) {
				throw new DomainException("Uma peça/insumo só é utilizada depois do início da execução.");
			}
			if (rejected && status.isAtOrAfter(ServiceOrderStatus.FINISHED)
					&& item.getUsageStatus() != InventoryItemUsageStatus.RELEASED) {
				throw new DomainException(
						"Com o orçamento reprovado, todas as reservas da OS são liberadas antes da finalização.");
			}
			if (status.isAtOrAfter(ServiceOrderStatus.FINISHED) && item.isReserved()) {
				throw new DomainException(
						"Uma OS finalizada não tem peças/insumos reservados: cada um foi utilizado ou liberado.");
			}
		}
	}

}
