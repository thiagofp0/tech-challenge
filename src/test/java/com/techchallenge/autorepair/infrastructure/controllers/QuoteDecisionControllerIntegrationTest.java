package com.techchallenge.autorepair.infrastructure.controllers;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.jayway.jsonpath.JsonPath;
import com.techchallenge.autorepair.core.domain.entities.ServiceOrder;
import com.techchallenge.autorepair.core.domain.enums.EmployeeRole;
import com.techchallenge.autorepair.core.domain.enums.InventoryItemUsageStatus;
import com.techchallenge.autorepair.core.domain.enums.QuoteStatus;
import com.techchallenge.autorepair.core.domain.enums.ServiceOrderStatus;
import com.techchallenge.autorepair.core.domain.enums.UnitOfMeasure;
import com.techchallenge.autorepair.core.repositories.ServiceOrderRepository;
import com.techchallenge.autorepair.infrastructure.plugin.config.database.PostgresTestcontainersConfig;
import com.techchallenge.autorepair.infrastructure.plugin.repositories.ServiceOrderTestFixtures;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.mail.MailSendException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

/**
 * Fluxo da decisão do orçamento pelo cliente (fluxos 1.6 e 2; ADR-0010, ADR-0026,
 * ADR-0027): o diagnóstico é finalizado pela API, o token é lido do link do e-mail
 * entregue ao provedor simulado, e o cliente abre e confirma a decisão sem JWT. A
 * reprovação finaliza a OS e avisa o cliente por e-mail (fluxo 1.9; issue #101).
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(PostgresTestcontainersConfig.class)
class QuoteDecisionControllerIntegrationTest {

	private static final Pattern DECISION_LINK = Pattern
		.compile("http://localhost:8080/quote-decisions/([A-Za-z0-9_-]{43})\\?decision=APPROVED");

	/** Um token no formato certo que nenhum orçamento recebeu. */
	private static final String UNKNOWN_TOKEN = "Ab1-_Ab1-_Ab1-_Ab1-_Ab1-_Ab1-_Ab1-_Ab1-_Ab1";

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private JdbcClient jdbcClient;

	@Autowired
	private ServiceOrderRepository serviceOrderRepository;

	/** O provedor de e-mail é simulado: o token vem do link da mensagem entregue a ele. */
	@MockitoBean
	private JavaMailSender mailSender;

	private UUID mechanicId;
	private UUID oilId;
	private String plate;
	private UUID orderId;
	private String token;

	/**
	 * OS aguardando aprovação: troca de óleo (R$ 10) × 2 e 2,5 litros de óleo (R$ 10 o
	 * litro) reservados de 10 em mãos. Orçamento de R$ 45,00.
	 */
	@BeforeEach
	void orderAwaitingApproval() throws Exception {
		String cpf = ServiceOrderTestFixtures.randomCpf();
		plate = ServiceOrderTestFixtures.randomLicensePlate();
		UUID customerId = ServiceOrderTestFixtures.insertCustomer(jdbcClient, cpf);
		ServiceOrderTestFixtures.insertVehicle(jdbcClient, customerId, plate);
		mechanicId = ServiceOrderTestFixtures.insertMechanic(jdbcClient);
		UUID oilChangeId = UUID.randomUUID();
		ServiceOrderTestFixtures.insertRepairJob(jdbcClient, oilChangeId);
		oilId = UUID.randomUUID();
		ServiceOrderTestFixtures.insertInventoryItem(jdbcClient, oilId, UnitOfMeasure.LITER);
		perform(post("/inventory-items/" + oilId + "/stock-entries"), "{\"quantity\": 10}");

		String opened = mockMvc
			.perform(post("/service-orders").with(mechanicToken())
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"documentType\": \"CPF\", \"documentNumber\": \"%s\", \"licensePlate\": \"%s\"}"
					.formatted(cpf, plate)))
			.andExpect(status().isCreated())
			.andReturn()
			.getResponse()
			.getContentAsString();
		orderId = UUID.fromString(JsonPath.read(opened, "$.id"));
		perform(post("/service-orders/" + orderId + "/requested-repair-jobs"),
				"{\"repairJobId\": \"%s\", \"quantity\": 2}".formatted(oilChangeId));
		perform(post("/service-orders/" + orderId + "/inventory-items"),
				"{\"inventoryItemId\": \"%s\", \"quantity\": 2.5}".formatted(oilId));
		mockMvc.perform(post("/service-orders/" + orderId + "/diagnosis/finish").with(mechanicToken()))
			.andExpect(status().isOk());

		ArgumentCaptor<SimpleMailMessage> email = ArgumentCaptor.forClass(SimpleMailMessage.class);
		verify(mailSender).send(email.capture());
		Matcher link = DECISION_LINK.matcher(email.getValue().getText());
		assertThat(link.find()).isTrue();
		token = link.group(1);
	}

	@Test
	void shouldShowTheQuoteWithoutLoginAndWithoutDecidingAnything() throws Exception {
		mockMvc.perform(get("/quote-decisions/" + token).param("decision", "APPROVED"))
			.andExpect(status().isOk())
			.andExpect(content().contentTypeCompatibleWith(MediaType.TEXT_HTML))
			.andExpect(content().string(containsString(plate)))
			.andExpect(content().string(containsString("Serviços solicitados")))
			.andExpect(content().string(containsString("Peças e insumos")))
			.andExpect(content().string(containsString("2,5")))
			.andExpect(content().string(containsString("45,00")))
			.andExpect(content().string(containsString("Confirmar aprovação do orçamento")))
			.andExpect(content().string(not(containsString("Confirmar reprovação do orçamento"))))
			.andExpect(header().string("Referrer-Policy", "no-referrer"))
			.andExpect(header().string("Content-Security-Policy", containsString("default-src 'none'")))
			.andExpect(header().string("Cache-Control", containsString("no-store")));

		ServiceOrder order = serviceOrderRepository.findById(orderId).orElseThrow();
		assertThat(order.getStatus()).isEqualTo(ServiceOrderStatus.AWAITING_APPROVAL);
		assertThat(order.getQuote().orElseThrow().getStatus()).isEqualTo(QuoteStatus.PENDING);
	}

	@Test
	void shouldOfferBothDecisionsWhenTheLinkHasNone() throws Exception {
		mockMvc.perform(get("/quote-decisions/" + token).param("decision", "PENDING"))
			.andExpect(status().isOk())
			.andExpect(content().string(containsString("Confirmar aprovação do orçamento")))
			.andExpect(content().string(containsString("Confirmar reprovação do orçamento")));
	}

	@Test
	void shouldRecordTheApprovalKeepingTheReservations() throws Exception {
		decide("APPROVED").andExpect(status().isSeeOther())
			.andExpect(redirectedUrl("/quote-decisions/" + token));

		ServiceOrder order = serviceOrderRepository.findById(orderId).orElseThrow();
		assertThat(order.getStatus()).isEqualTo(ServiceOrderStatus.AWAITING_APPROVAL);
		assertThat(order.getQuote().orElseThrow().getStatus()).isEqualTo(QuoteStatus.APPROVED);
		assertThat(order.getQuote().orElseThrow().getDecidedAt()).isNotNull();
		assertThat(order.getInventoryItems()).allMatch(item -> item.getUsageStatus() == InventoryItemUsageStatus.RESERVED);
		expectStock(10, 2.5);

		mockMvc.perform(get("/quote-decisions/" + token))
			.andExpect(status().isOk())
			.andExpect(content().string(containsString("aprovado</strong> em")))
			.andExpect(content().string(not(containsString("Confirmar"))));
		// Só o e-mail do orçamento: a OS aprovada ainda vai ser executada
		verify(mailSender, times(1)).send(any(SimpleMailMessage.class));
	}

	@Test
	void shouldFinishTheOrderAndReleaseTheReservationsWhenTheQuoteIsRejected() throws Exception {
		decide("REJECTED").andExpect(status().isSeeOther());

		ServiceOrder order = serviceOrderRepository.findById(orderId).orElseThrow();
		assertThat(order.getStatus()).isEqualTo(ServiceOrderStatus.FINISHED);
		assertThat(order.getFinishedAt()).isNotNull();
		assertThat(order.getExecutionStartedAt()).isNull();
		assertThat(order.getQuote().orElseThrow().getStatus()).isEqualTo(QuoteStatus.REJECTED);
		assertThat(order.getInventoryItems()).singleElement()
			.satisfies(item -> assertThat(item.getUsageStatus()).isEqualTo(InventoryItemUsageStatus.RELEASED));
		// A reserva volta a ficar disponível; a quantidade em mãos não muda (ADR-0009)
		expectStock(10, 0);

		mockMvc.perform(get("/quote-decisions/" + token))
			.andExpect(status().isOk())
			.andExpect(content().string(containsString("reprovado</strong> em")));
	}

	@Test
	void shouldTellTheCustomerThatTheVehicleIsReadyWithoutTheServiceWhenTheQuoteIsRejected() throws Exception {
		decide("REJECTED").andExpect(status().isSeeOther());

		// O 1º e-mail é o orçamento; o 2º, o aviso de OS finalizada (fluxo 1.9)
		ArgumentCaptor<SimpleMailMessage> emails = ArgumentCaptor.forClass(SimpleMailMessage.class);
		verify(mailSender, times(2)).send(emails.capture());
		SimpleMailMessage finished = emails.getAllValues().getLast();
		assertThat(finished.getTo()).containsExactly("cliente@teste.com");
		assertThat(finished.getSubject()).isEqualTo("Seu veículo " + plate + " está pronto para retirada");
		assertThat(finished.getText()).contains("A ordem de serviço " + orderId)
			.contains("Fiat Argo (placa " + plate + ") foi finalizada.")
			.contains("Como o orçamento foi reprovado, o serviço não foi executado.")
			.contains("O veículo já pode ser retirado na oficina.");
	}

	@Test
	void shouldKeepTheRejectionWhenTheFinishedOrderEmailCannotBeSent() throws Exception {
		doThrow(new MailSendException("SMTP fora do ar")).when(mailSender).send(any(SimpleMailMessage.class));

		decide("REJECTED").andExpect(status().isSeeOther())
			.andExpect(redirectedUrl("/quote-decisions/" + token));

		ServiceOrder order = serviceOrderRepository.findById(orderId).orElseThrow();
		assertThat(order.getStatus()).isEqualTo(ServiceOrderStatus.FINISHED);
		assertThat(order.getQuote().orElseThrow().getStatus()).isEqualTo(QuoteStatus.REJECTED);
		expectStock(10, 0);
	}

	@Test
	void shouldNotDecideTheSameQuoteTwice() throws Exception {
		decide("APPROVED").andExpect(status().isSeeOther());

		decide("REJECTED").andExpect(status().isUnprocessableContent())
			.andExpect(content().contentTypeCompatibleWith(MediaType.TEXT_HTML))
			.andExpect(content().string(containsString("O orçamento desta OS já foi aprovado.")));
		assertThat(serviceOrderRepository.findById(orderId).orElseThrow().getStatus())
			.isEqualTo(ServiceOrderStatus.AWAITING_APPROVAL);
	}

	@Test
	void shouldRequireADecision() throws Exception {
		decide("PENDING").andExpect(status().isUnprocessableContent())
			.andExpect(content().string(containsString("Informe se o orçamento é aprovado ou reprovado.")));
	}

	@Test
	void shouldShowAnErrorPageForAnUnknownLink() throws Exception {
		mockMvc.perform(get("/quote-decisions/" + UNKNOWN_TOKEN))
			.andExpect(status().isNotFound())
			.andExpect(content().contentTypeCompatibleWith(MediaType.TEXT_HTML))
			.andExpect(content().string(containsString("Link de decisão inválido.")));
		mockMvc.perform(post("/quote-decisions/" + UNKNOWN_TOKEN).param("decision", "APPROVED"))
			.andExpect(status().isNotFound());
	}

	@Test
	void shouldShowAnErrorPageForALinkOutsideTheGeneratedFormat() throws Exception {
		mockMvc.perform(get("/quote-decisions/curto"))
			.andExpect(status().isUnprocessableContent())
			.andExpect(content().string(containsString("Link de decisão inválido.")));
	}

	@Test
	void shouldKeepRequiringTheJwtOnTheAdministrativeApi() throws Exception {
		mockMvc.perform(get("/inventory-items/" + oilId)).andExpect(status().isUnauthorized());
	}

	private ResultActions decide(String decision) throws Exception {
		return mockMvc.perform(post("/quote-decisions/" + token).param("decision", decision));
	}

	private void perform(MockHttpServletRequestBuilder request,
			String body) throws Exception {
		mockMvc.perform(request.with(mechanicToken()).contentType(MediaType.APPLICATION_JSON).content(body))
			.andExpect(status().isOk());
	}

	private void expectStock(double onHand, double reserved) throws Exception {
		mockMvc.perform(get("/inventory-items/" + oilId).with(mechanicToken()))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.onHandQuantity").value(onHand))
			.andExpect(jsonPath("$.reservedQuantity").value(reserved));
	}

	private RequestPostProcessor mechanicToken() {
		return jwt().jwt(jwt -> jwt.subject(mechanicId.toString()).claim("role", EmployeeRole.MECHANIC.name()));
	}

}
