package com.techchallenge.autorepair.infrastructure.plugin.services;

import static com.techchallenge.autorepair.infrastructure.mappers.BrazilianFormat.money;
import static com.techchallenge.autorepair.infrastructure.mappers.BrazilianFormat.quantity;

import java.util.List;

import com.techchallenge.autorepair.core.domain.entities.Customer;
import com.techchallenge.autorepair.core.domain.entities.Quote;
import com.techchallenge.autorepair.core.domain.entities.ServiceOrder;
import com.techchallenge.autorepair.core.domain.entities.ServiceOrderInventoryItem;
import com.techchallenge.autorepair.core.domain.entities.ServiceOrderRepairJob;
import com.techchallenge.autorepair.core.domain.entities.Vehicle;
import com.techchallenge.autorepair.core.domain.enums.QuoteStatus;
import com.techchallenge.autorepair.core.domain.enums.ServiceOrderStatus;
import com.techchallenge.autorepair.core.repositories.ServiceOrderRepository;
import com.techchallenge.autorepair.core.services.CustomerNotificationService;
import com.techchallenge.autorepair.infrastructure.controllers.QuoteDecisionController;
import com.techchallenge.autorepair.infrastructure.plugin.clients.EmailClient;
import com.techchallenge.autorepair.infrastructure.plugin.config.notification.CustomerNotificationProperties;
import com.techchallenge.autorepair.infrastructure.plugin.security.QuoteDecisionTokens;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.util.UriComponentsBuilder;

/**
 * Notificações ao cliente por e-mail (ADR-0010, ADR-0026), entregues ao provedor pelo
 * {@link EmailClient}.
 * <p>
 * <b>Orçamento para aprovação</b>, na ordem:
 * <ol>
 * <li>gera o token de decisão de uso único e grava só o hash dele no orçamento, para que
 * os links funcionem quando o cliente clicar;</li>
 * <li>monta o e-mail em português com o veículo, os serviços (separando os solicitados dos
 * não solicitados), as peças/insumos, os totais e os links de aprovar e reprovar;</li>
 * <li>entrega ao provedor.</li>
 * </ol>
 * Os links abrem a confirmação da decisão ({@link QuoteDecisionController}, com
 * {@code decision=APPROVED|REJECTED}): abrir o link não decide nada, para que um leitor de
 * e-mail que visita os links sozinho não aprove o orçamento (issue #31).
 * <p>
 * <b>OS finalizada</b> (issue #101): avisa que o veículo pode ser retirado; se o orçamento
 * foi reprovado, diz que o serviço não foi executado.
 * <p>
 * Qualquer falha (banco ou SMTP) é registrada no log e devolvida como {@code false}: a
 * mudança de status que motivou o e-mail já está gravada e continua valendo.
 */
@Slf4j
@Component
public class CustomerNotificationServiceImpl implements CustomerNotificationService {

	private final ServiceOrderRepository serviceOrderRepository;
	private final QuoteDecisionTokens decisionTokens;
	private final EmailClient emailClient;
	private final CustomerNotificationProperties properties;

	public CustomerNotificationServiceImpl(ServiceOrderRepository serviceOrderRepository,
			QuoteDecisionTokens decisionTokens, EmailClient emailClient, CustomerNotificationProperties properties) {
		this.serviceOrderRepository = serviceOrderRepository;
		this.decisionTokens = decisionTokens;
		this.emailClient = emailClient;
		this.properties = properties;
	}

	@Override
	public boolean sendQuoteForApproval(Customer customer, Vehicle vehicle, ServiceOrder serviceOrder) {
		try {
			Quote quote = serviceOrder.getQuote()
				.orElseThrow(() -> new IllegalStateException("A OS " + serviceOrder.getId() + " não tem orçamento."));
			String token = decisionTokens.generate();
			serviceOrderRepository.saveQuoteDecisionTokenHash(serviceOrder.getId(), decisionTokens.hash(token));
			emailClient.send(properties.from(), customer.getEmail().value(), subject(vehicle),
					body(customer, vehicle, serviceOrder, quote, token));
			log.info("Orçamento da OS {} enviado ao cliente {}.", serviceOrder.getId(), customer.getId());
			return true;
		}
		catch (RuntimeException e) {
			log.error("Não foi possível enviar o orçamento da OS {} ao cliente {}.", serviceOrder.getId(),
					customer.getId(), e);
			return false;
		}
	}

	@Override
	public boolean notifyServiceOrderFinished(Customer customer, Vehicle vehicle, ServiceOrder serviceOrder) {
		try {
			if (serviceOrder.getStatus() != ServiceOrderStatus.FINISHED) {
				throw new IllegalStateException("A OS " + serviceOrder.getId() + " não está finalizada.");
			}
			emailClient.send(properties.from(), customer.getEmail().value(), finishedSubject(vehicle),
					finishedBody(customer, vehicle, serviceOrder));
			log.info("Aviso de OS {} finalizada enviado ao cliente {}.", serviceOrder.getId(), customer.getId());
			return true;
		}
		catch (RuntimeException e) {
			log.error("Não foi possível avisar o cliente {} de que a OS {} foi finalizada.", customer.getId(),
					serviceOrder.getId(), e);
			return false;
		}
	}

	private static String finishedSubject(Vehicle vehicle) {
		return "Seu veículo " + vehicle.getLicensePlate().value() + " está pronto para retirada";
	}

	private static String finishedBody(Customer customer, Vehicle vehicle, ServiceOrder order) {
		boolean rejected = order.getQuote().map(quote -> quote.getStatus() == QuoteStatus.REJECTED).orElse(false);
		StringBuilder text = new StringBuilder();
		text.append("Olá, ").append(customer.getName()).append(".\n\n");
		text.append("A ordem de serviço ")
			.append(order.getId())
			.append(" do seu veículo ")
			.append(vehicle.getBrand())
			.append(' ')
			.append(vehicle.getModel())
			.append(" (placa ")
			.append(vehicle.getLicensePlate().value())
			.append(") foi finalizada.\n\n");
		if (rejected) {
			text.append("Como o orçamento foi reprovado, o serviço não foi executado. ");
		}
		else {
			text.append("O serviço foi concluído. ");
		}
		text.append("O veículo já pode ser retirado na oficina.\n\n");
		text.append("Atenciosamente,\nEquipe da oficina\n");
		return text.toString();
	}

	private static String subject(Vehicle vehicle) {
		return "Orçamento do seu veículo " + vehicle.getLicensePlate().value() + " aguardando aprovação";
	}

	private String body(Customer customer, Vehicle vehicle, ServiceOrder order, Quote quote, String token) {
		StringBuilder text = new StringBuilder();
		text.append("Olá, ").append(customer.getName()).append(".\n\n");
		text.append("O diagnóstico do seu veículo ")
			.append(vehicle.getBrand())
			.append(' ')
			.append(vehicle.getModel())
			.append(" (placa ")
			.append(vehicle.getLicensePlate().value())
			.append(") foi concluído. Este é o orçamento da ordem de serviço ")
			.append(order.getId())
			.append(".\n\n");
		appendRepairJobs(text, "Serviços solicitados", order.getRequestedRepairJobs());
		appendRepairJobs(text, "Serviços recomendados pelo mecânico (não solicitados)", order.getUnrequestedRepairJobs());
		appendInventoryItems(text, order.getInventoryItems());
		text.append("Total dos serviços: ").append(money(quote.getServicesTotal())).append('\n');
		text.append("Total das peças e insumos: ").append(money(quote.getPartsTotal())).append('\n');
		text.append("Valor total: ").append(money(quote.getTotalAmount())).append("\n\n");
		text.append("Para aprovar o orçamento, acesse:\n").append(decisionLink(token, QuoteStatus.APPROVED)).append("\n\n");
		text.append("Para reprovar o orçamento, acesse:\n").append(decisionLink(token, QuoteStatus.REJECTED)).append("\n\n");
		text.append("Ao abrir o link, você confere o resumo e confirma a decisão antes de ela ser registrada. ")
			.append("Os links valem até o orçamento ser aprovado ou reprovado.\n\n");
		text.append("Atenciosamente,\nEquipe da oficina\n");
		return text.toString();
	}

	private static void appendRepairJobs(StringBuilder text, String title, List<ServiceOrderRepairJob> jobs) {
		if (jobs.isEmpty()) {
			return;
		}
		text.append(title).append(":\n");
		for (ServiceOrderRepairJob job : jobs) {
			text.append("- ")
				.append(job.getName())
				.append(": ")
				.append(job.getQuantity())
				.append(" × ")
				.append(money(job.getUnitPrice()))
				.append(" = ")
				.append(money(job.getTotalPrice()))
				.append('\n');
		}
		text.append('\n');
	}

	private static void appendInventoryItems(StringBuilder text, List<ServiceOrderInventoryItem> items) {
		if (items.isEmpty()) {
			return;
		}
		text.append("Peças e insumos:\n");
		for (ServiceOrderInventoryItem item : items) {
			text.append("- ")
				.append(item.getName())
				.append(": ")
				.append(quantity(item.getReservedQuantity()))
				.append(" × ")
				.append(money(item.getUnitPrice()))
				.append(" = ")
				.append(money(item.getReservedTotalPrice()))
				.append('\n');
		}
		text.append('\n');
	}

	/** Link de decisão: {@code <APP_PUBLIC_URL>/quote-decisions/<token>?decision=APPROVED|REJECTED}. */
	String decisionLink(String token, QuoteStatus decision) {
		return UriComponentsBuilder.fromUri(properties.publicUrl())
			.path(QuoteDecisionController.PATH)
			.queryParam(QuoteDecisionController.DECISION_PARAM, decision.name())
			.buildAndExpand(token)
			.toUriString();
	}

}
