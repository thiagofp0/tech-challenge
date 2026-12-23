package com.techchallenge.autorepair.infrastructure.controllers;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.jayway.jsonpath.JsonPath;
import com.techchallenge.autorepair.core.domain.base.events.DomainEvent;
import com.techchallenge.autorepair.core.domain.enums.EmployeeRole;
import com.techchallenge.autorepair.core.domain.enums.ServiceOrderStatus;
import com.techchallenge.autorepair.core.domain.enums.UnitOfMeasure;
import com.techchallenge.autorepair.core.domain.events.DiagnosisFinished;
import com.techchallenge.autorepair.core.domain.events.InventoryItemReservationReleased;
import com.techchallenge.autorepair.core.domain.events.InventoryItemReserved;
import com.techchallenge.autorepair.core.domain.events.QuoteGenerated;
import com.techchallenge.autorepair.core.domain.events.QuoteRejected;
import com.techchallenge.autorepair.core.domain.events.RequestedRepairJobAdded;
import com.techchallenge.autorepair.core.domain.events.ServiceOrderOpened;
import com.techchallenge.autorepair.core.domain.events.ServiceOrderStatusChanged;
import com.techchallenge.autorepair.infrastructure.plugin.config.database.PostgresTestcontainersConfig;
import com.techchallenge.autorepair.infrastructure.plugin.events.PublishedDomainEvent;
import com.techchallenge.autorepair.infrastructure.plugin.repositories.ServiceOrderTestFixtures;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

/**
 * Os eventos de domínio da OS de ponta a ponta (issue #39, ADR-0031), com banco real: cada
 * comando publica os seus fatos na ordem do Event Storming, e as políticas de notificação
 * reagem a eles (o orçamento gerado e a OS finalizada mandam os dois e-mails do cliente).
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(PostgresTestcontainersConfig.class)
@RecordApplicationEvents
class ServiceOrderDomainEventsIntegrationTest {

	private static final Pattern REJECT_LINK = Pattern
		.compile("http://localhost:8080/quote-decisions/([A-Za-z0-9_-]{43})\\?decision=REJECTED");

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private JdbcClient jdbcClient;

	@Autowired
	private ApplicationEvents applicationEvents;

	@MockitoBean
	private JavaMailSender mailSender;

	@Test
	void shouldPublishTheFactsOfTheOrderAndNotifyTheCustomerFromThem() throws Exception {
		String cpf = ServiceOrderTestFixtures.randomCpf();
		String plate = ServiceOrderTestFixtures.randomLicensePlate();
		UUID customerId = ServiceOrderTestFixtures.insertCustomer(jdbcClient, cpf);
		UUID vehicleId = ServiceOrderTestFixtures.insertVehicle(jdbcClient, customerId, plate);
		UUID attendantId = ServiceOrderTestFixtures.insertAttendant(jdbcClient);
		UUID mechanicId = ServiceOrderTestFixtures.insertMechanic(jdbcClient);
		UUID oilChangeId = UUID.randomUUID();
		ServiceOrderTestFixtures.insertRepairJob(jdbcClient, oilChangeId);
		UUID oilId = UUID.randomUUID();
		ServiceOrderTestFixtures.insertInventoryItem(jdbcClient, oilId, UnitOfMeasure.LITER);
		as(mechanicId, post("/inventory-items/" + oilId + "/stock-entries"), "{\"quantity\": 10}")
			.andExpect(status().isOk());

		String opened = as(attendantId, post("/service-orders"), """
				{"documentType": "CPF", "documentNumber": "%s", "licensePlate": "%s"}
				""".formatted(cpf, plate))
			.andExpect(status().isCreated())
			.andReturn()
			.getResponse()
			.getContentAsString();
		UUID orderId = UUID.fromString(JsonPath.read(opened, "$.id"));
		String path = "/service-orders/" + orderId;
		as(mechanicId, post(path + "/requested-repair-jobs"), "{\"repairJobId\": \"%s\"}".formatted(oilChangeId))
			.andExpect(status().isOk());
		as(mechanicId, post(path + "/inventory-items"),
				"{\"inventoryItemId\": \"%s\", \"quantity\": 2.5}".formatted(oilId))
			.andExpect(status().isOk());
		as(mechanicId, post(path + "/diagnosis/finish"), null).andExpect(status().isOk())
			.andExpect(jsonPath("$.quoteEmailSent").value(true));
		mockMvc.perform(post("/quote-decisions/" + rejectionTokenOfTheQuoteEmail()).param("decision", "REJECTED"))
			.andExpect(status().isSeeOther());

		List<DomainEvent> events = applicationEvents.stream(PublishedDomainEvent.class)
			.map(published -> (DomainEvent) published.getEvent())
			.filter(event -> event.aggregateId().equals(orderId))
			.toList();
		assertThat(events).<Class<?>>extracting(DomainEvent::getClass)
			.containsExactly(ServiceOrderOpened.class, ServiceOrderStatusChanged.class,
					RequestedRepairJobAdded.class, ServiceOrderStatusChanged.class, InventoryItemReserved.class,
					DiagnosisFinished.class, ServiceOrderStatusChanged.class, QuoteGenerated.class,
					QuoteRejected.class, InventoryItemReservationReleased.class, ServiceOrderStatusChanged.class);
		assertThat(events).filteredOn(ServiceOrderStatusChanged.class::isInstance)
			.extracting(event -> ((ServiceOrderStatusChanged) event).toStatus())
			.containsExactly(ServiceOrderStatus.RECEIVED, ServiceOrderStatus.IN_DIAGNOSIS,
					ServiceOrderStatus.AWAITING_APPROVAL, ServiceOrderStatus.FINISHED);
		assertThat(events).first()
			.isEqualTo(new ServiceOrderOpened(orderId, customerId, vehicleId, attendantId, events.getFirst()
				.occurredAt()));
		// O orçamento e o aviso de OS finalizada, cada um vindo da sua política
		verify(mailSender, times(2)).send(any(SimpleMailMessage.class));
	}

	private String rejectionTokenOfTheQuoteEmail() {
		ArgumentCaptor<SimpleMailMessage> quoteEmail = ArgumentCaptor.forClass(SimpleMailMessage.class);
		verify(mailSender).send(quoteEmail.capture());
		Matcher link = REJECT_LINK.matcher(quoteEmail.getValue().getText());
		assertThat(link.find()).isTrue();
		return link.group(1);
	}

	private ResultActions as(UUID employeeId, MockHttpServletRequestBuilder request, String body) throws Exception {
		request.with(employee(employeeId));
		if (body != null) {
			request.contentType(MediaType.APPLICATION_JSON).content(body);
		}
		return mockMvc.perform(request);
	}

	private static RequestPostProcessor employee(UUID employeeId) {
		return jwt().jwt(token -> token.subject(employeeId.toString()).claim("role", EmployeeRole.MECHANIC.name()));
	}

}
