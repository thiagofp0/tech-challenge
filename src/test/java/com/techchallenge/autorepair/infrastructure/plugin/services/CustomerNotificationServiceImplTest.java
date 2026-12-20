package com.techchallenge.autorepair.infrastructure.plugin.services;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import java.net.URI;
import java.security.SecureRandom;
import java.util.List;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.techchallenge.autorepair.core.domain.entities.Customer;
import com.techchallenge.autorepair.core.domain.entities.ServiceOrder;
import com.techchallenge.autorepair.core.domain.entities.ServiceOrderTestBuilder;
import com.techchallenge.autorepair.core.domain.entities.Vehicle;
import com.techchallenge.autorepair.core.domain.enums.DocumentType;
import com.techchallenge.autorepair.core.domain.enums.QuoteStatus;
import com.techchallenge.autorepair.core.domain.enums.ServiceOrderStatus;
import com.techchallenge.autorepair.core.domain.valueobjects.CustomerDocument;
import com.techchallenge.autorepair.core.domain.valueobjects.Email;
import com.techchallenge.autorepair.core.domain.valueobjects.LicensePlate;
import com.techchallenge.autorepair.core.domain.valueobjects.ModelYear;
import com.techchallenge.autorepair.core.domain.valueobjects.PhoneNumber;
import com.techchallenge.autorepair.core.repositories.ServiceOrderRepository;
import com.techchallenge.autorepair.infrastructure.plugin.clients.EmailClient;
import com.techchallenge.autorepair.infrastructure.plugin.config.notification.CustomerNotificationProperties;
import com.techchallenge.autorepair.infrastructure.plugin.security.QuoteDecisionTokens;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.mail.MailSendException;

@ExtendWith(MockitoExtension.class)
class CustomerNotificationServiceImplTest {

	private static final Pattern APPROVE_LINK = Pattern
		.compile("https://oficina\\.exemplo\\.com/quote-decisions/([A-Za-z0-9_-]{43})\\?decision=APPROVED");
	private static final Pattern REJECT_LINK = Pattern
		.compile("https://oficina\\.exemplo\\.com/quote-decisions/([A-Za-z0-9_-]{43})\\?decision=REJECTED");

	@Mock
	private ServiceOrderRepository serviceOrderRepository;

	@Mock
	private EmailClient emailClient;

	private final QuoteDecisionTokens decisionTokens = new QuoteDecisionTokens(new SecureRandom());

	private CustomerNotificationServiceImpl service;

	private final UUID customerId = UUID.randomUUID();
	private final Customer customer = new Customer(customerId, "Maria Silva",
			CustomerDocument.of(DocumentType.CPF, "52998224725"), Email.of("maria@exemplo.com"),
			PhoneNumber.of("11987654321"), 0L);
	private final Vehicle vehicle = new Vehicle(UUID.randomUUID(), customerId, LicensePlate.of("ABC1D23"), "Fiat",
			"Argo", ModelYear.of(2022), 0L);

	@BeforeEach
	void setUp() {
		service = new CustomerNotificationServiceImpl(serviceOrderRepository, decisionTokens, emailClient,
				new CustomerNotificationProperties(URI.create("https://oficina.exemplo.com"), "oficina@exemplo.com"));
	}

	/** Troca de óleo 120 × 1 (solicitado), alinhamento 80 × 2 (não solicitado), óleo 45,50 × 4,5. */
	private static ServiceOrder awaitingApproval() {
		return ServiceOrderTestBuilder.inStatus(ServiceOrderStatus.AWAITING_APPROVAL).build();
	}

	private String sentText() {
		ArgumentCaptor<String> text = ArgumentCaptor.forClass(String.class);
		verify(emailClient).send(eq("oficina@exemplo.com"), eq("maria@exemplo.com"), anyString(), text.capture());
		return text.getValue();
	}

	@Test
	void shouldSendTheQuoteToTheCustomerEmail() {
		ServiceOrder order = awaitingApproval();

		boolean sent = service.sendQuoteForApproval(customer, vehicle, order);

		assertThat(sent).isTrue();
		verify(emailClient).send(eq("oficina@exemplo.com"), eq("maria@exemplo.com"),
				eq("Orçamento do seu veículo ABC1D23 aguardando aprovação"), anyString());
	}

	@Test
	void shouldDescribeTheVehicleTheServicesThePartsAndTheTotals() {
		ServiceOrder order = awaitingApproval();

		service.sendQuoteForApproval(customer, vehicle, order);

		// O formato brasileiro separa "R$" do valor por um espaço não separável
		String text = sentText().replace('\u00a0', ' ');
		assertThat(text).contains("Olá, Maria Silva.")
			.contains("Fiat Argo (placa ABC1D23)")
			.contains(order.getId().toString())
			.contains("Serviços solicitados:\n- Troca de óleo: 1 × R$ 120,00 = R$ 120,00")
			.contains("Serviços recomendados pelo mecânico (não solicitados):\n- Alinhamento: 2 × R$ 80,00 = R$ 160,00")
			.contains("Peças e insumos:\n- Óleo 5W30: 4,5 × R$ 45,50 = R$ 204,75")
			.contains("Total dos serviços: R$ 280,00")
			.contains("Total das peças e insumos: R$ 204,75")
			.contains("Valor total: R$ 484,75");
	}

	@Test
	void shouldLeaveOutTheSectionsWithoutItems() {
		ServiceOrder onlyRequested = ServiceOrderTestBuilder.inStatus(ServiceOrderStatus.AWAITING_APPROVAL)
			.repairJobs(List.of(ServiceOrderTestBuilder.repairJob(true, "Troca de óleo", "120.00", 1)))
			.inventoryItems(List.of())
			.build();

		service.sendQuoteForApproval(customer, vehicle, onlyRequested);

		assertThat(sentText()).doesNotContain("não solicitados").doesNotContain("Peças e insumos:");
	}

	@Test
	void shouldLinkToTheConfirmationOfEachDecisionWithTheSameTokenAndStoreOnlyItsHash() {
		ServiceOrder order = awaitingApproval();

		service.sendQuoteForApproval(customer, vehicle, order);

		String text = sentText();
		Matcher approve = APPROVE_LINK.matcher(text);
		Matcher reject = REJECT_LINK.matcher(text);
		assertThat(approve.find()).isTrue();
		assertThat(reject.find()).isTrue();
		String token = approve.group(1);
		assertThat(reject.group(1)).isEqualTo(token);
		verify(serviceOrderRepository).saveQuoteDecisionTokenHash(order.getId(), decisionTokens.hash(token));
	}

	@Test
	void shouldGenerateANewTokenForEachQuoteSent() {
		ServiceOrder order = awaitingApproval();

		service.sendQuoteForApproval(customer, vehicle, order);
		service.sendQuoteForApproval(customer, vehicle, order);

		ArgumentCaptor<String> hashes = ArgumentCaptor.forClass(String.class);
		verify(serviceOrderRepository, times(2))
			.saveQuoteDecisionTokenHash(eq(order.getId()), hashes.capture());
		assertThat(hashes.getAllValues()).doesNotHaveDuplicates();
	}

	@Test
	void shouldReportTheFailureWhenTheProviderRefusesTheEmail() {
		doThrow(new MailSendException("SMTP fora do ar")).when(emailClient)
			.send(anyString(), anyString(), anyString(), anyString());

		assertThat(service.sendQuoteForApproval(customer, vehicle, awaitingApproval())).isFalse();
	}

	@Test
	void shouldNotSendTheEmailWhenTheTokenCannotBeStored() {
		doThrow(new DataAccessResourceFailureException("Banco fora do ar")).when(serviceOrderRepository)
			.saveQuoteDecisionTokenHash(any(), anyString());

		assertThat(service.sendQuoteForApproval(customer, vehicle, awaitingApproval())).isFalse();
		verifyNoInteractions(emailClient);
	}

	@Test
	void shouldNotSendAnOrderWithoutQuote() {
		ServiceOrder inDiagnosis = ServiceOrderTestBuilder.inStatus(ServiceOrderStatus.IN_DIAGNOSIS).build();

		assertThat(service.sendQuoteForApproval(customer, vehicle, inDiagnosis)).isFalse();
		verifyNoInteractions(serviceOrderRepository, emailClient);
	}

	@Test
	void shouldTellTheCustomerThatTheVehicleIsReadyWhenTheServiceWasDone() {
		ServiceOrder finished = ServiceOrderTestBuilder.inStatus(ServiceOrderStatus.FINISHED, QuoteStatus.APPROVED)
			.build();

		boolean sent = service.notifyServiceOrderFinished(customer, vehicle, finished);

		assertThat(sent).isTrue();
		verify(emailClient).send(eq("oficina@exemplo.com"), eq("maria@exemplo.com"),
				eq("Seu veículo ABC1D23 está pronto para retirada"), anyString());
		assertThat(sentText()).contains("Olá, Maria Silva.")
			.contains("A ordem de serviço " + finished.getId() + " do seu veículo Fiat Argo (placa ABC1D23) foi finalizada.")
			.contains("O serviço foi concluído. O veículo já pode ser retirado na oficina.")
			.doesNotContain("não foi executado");
	}

	@Test
	void shouldTellTheCustomerThatTheServiceWasNotDoneWhenTheQuoteWasRejected() {
		ServiceOrder rejected = ServiceOrderTestBuilder.inStatus(ServiceOrderStatus.FINISHED, QuoteStatus.REJECTED)
			.build();

		assertThat(service.notifyServiceOrderFinished(customer, vehicle, rejected)).isTrue();

		assertThat(sentText()).contains(rejected.getId().toString())
			.contains("Fiat Argo (placa ABC1D23)")
			.contains("Como o orçamento foi reprovado, o serviço não foi executado. "
					+ "O veículo já pode ser retirado na oficina.")
			.doesNotContain("O serviço foi concluído");
	}

	@Test
	void shouldReportTheFailureWhenTheProviderRefusesTheFinishedOrderEmail() {
		doThrow(new MailSendException("SMTP fora do ar")).when(emailClient)
			.send(anyString(), anyString(), anyString(), anyString());
		ServiceOrder finished = ServiceOrderTestBuilder.inStatus(ServiceOrderStatus.FINISHED, QuoteStatus.REJECTED)
			.build();

		assertThat(service.notifyServiceOrderFinished(customer, vehicle, finished)).isFalse();
	}

	@Test
	void shouldNotTellTheCustomerThatAnOrderNotFinishedIsReady() {
		assertThat(service.notifyServiceOrderFinished(customer, vehicle, awaitingApproval())).isFalse();
		verifyNoInteractions(emailClient);
	}

	@Test
	void shouldBuildTheDecisionLinkFromThePublicUrl() {
		assertThat(service.decisionLink("abc", QuoteStatus.REJECTED))
			.isEqualTo("https://oficina.exemplo.com/quote-decisions/abc?decision=REJECTED");
	}

}
