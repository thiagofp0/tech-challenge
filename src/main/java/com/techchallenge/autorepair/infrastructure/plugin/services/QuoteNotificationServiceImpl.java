package com.techchallenge.autorepair.infrastructure.plugin.services;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.util.List;
import java.util.Locale;

import com.techchallenge.autorepair.core.domain.entities.Customer;
import com.techchallenge.autorepair.core.domain.entities.Quote;
import com.techchallenge.autorepair.core.domain.entities.ServiceOrder;
import com.techchallenge.autorepair.core.domain.entities.ServiceOrderInventoryItem;
import com.techchallenge.autorepair.core.domain.entities.ServiceOrderRepairJob;
import com.techchallenge.autorepair.core.domain.entities.Vehicle;
import com.techchallenge.autorepair.core.domain.enums.QuoteStatus;
import com.techchallenge.autorepair.core.domain.valueobjects.Money;
import com.techchallenge.autorepair.core.repositories.ServiceOrderRepository;
import com.techchallenge.autorepair.core.services.QuoteNotificationService;
import com.techchallenge.autorepair.infrastructure.plugin.clients.EmailClient;
import com.techchallenge.autorepair.infrastructure.plugin.config.notification.QuoteNotificationProperties;
import com.techchallenge.autorepair.infrastructure.plugin.security.QuoteDecisionTokens;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.util.UriComponentsBuilder;

/**
 * Envio do orçamento ao cliente por e-mail (ADR-0010, ADR-0026), na ordem:
 * <ol>
 * <li>gera o token de decisão de uso único e grava só o hash dele no orçamento, para que
 * os links funcionem quando o cliente clicar;</li>
 * <li>monta o e-mail em português com o veículo, os serviços (separando os solicitados dos
 * não solicitados), as peças/insumos, os totais e os links de aprovar e reprovar;</li>
 * <li>entrega ao provedor pelo {@link EmailClient}.</li>
 * </ol>
 * Os links abrem a confirmação da decisão ({@value #DECISION_PATH}, com
 * {@code decision=APPROVED|REJECTED}): abrir o link não decide nada, para que um leitor de
 * e-mail que visita os links sozinho não aprove o orçamento (issue #31).
 * <p>
 * Qualquer falha (banco ou SMTP) é registrada no log e devolvida como {@code false}: o
 * fim do diagnóstico já está gravado e continua valendo.
 */
@Slf4j
@Component
public class QuoteNotificationServiceImpl implements QuoteNotificationService {

	static final String DECISION_PATH = "/quote-decisions/{token}";
	static final String DECISION_PARAM = "decision";
	private static final Locale PT_BR = Locale.of("pt", "BR");

	private final ServiceOrderRepository serviceOrderRepository;
	private final QuoteDecisionTokens decisionTokens;
	private final EmailClient emailClient;
	private final QuoteNotificationProperties properties;

	public QuoteNotificationServiceImpl(ServiceOrderRepository serviceOrderRepository,
			QuoteDecisionTokens decisionTokens, EmailClient emailClient, QuoteNotificationProperties properties) {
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
				.append(quantity(item.getReservedQuantity().value()))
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
			.path(DECISION_PATH)
			.queryParam(DECISION_PARAM, decision.name())
			.buildAndExpand(token)
			.toUriString();
	}

	/** Valor em reais no formato brasileiro, como "R$ 1.234,50" (até 3 casas, ADR-0015). */
	private static String money(Money money) {
		NumberFormat format = NumberFormat.getCurrencyInstance(PT_BR);
		format.setCurrency(money.currency());
		format.setMinimumFractionDigits(2);
		format.setMaximumFractionDigits(3);
		return format.format(money.amount());
	}

	/** Quantidade no formato brasileiro, sem zeros à direita, como "4,5". */
	private static String quantity(BigDecimal value) {
		NumberFormat format = NumberFormat.getNumberInstance(PT_BR);
		format.setMaximumFractionDigits(3);
		return format.format(value);
	}

}
