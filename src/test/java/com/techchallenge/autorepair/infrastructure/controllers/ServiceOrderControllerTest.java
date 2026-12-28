package com.techchallenge.autorepair.infrastructure.controllers;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import java.time.LocalDate;

import com.techchallenge.autorepair.core.application.DiagnosisApplication;
import com.techchallenge.autorepair.core.application.ExecutionApplication;
import com.techchallenge.autorepair.core.application.ServiceOrderApplication;
import com.techchallenge.autorepair.core.domain.commands.serviceorder.CalculateAverageExecutionTimeCommand;
import com.techchallenge.autorepair.core.domain.results.AverageExecutionTimeResult;
import com.techchallenge.autorepair.core.domain.valueobjects.Period;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Parâmetros e erros da consulta do tempo médio de execução (issue #47), sem banco e com as
 * Applications simuladas. O token e o cálculo no banco são testados em
 * {@link ServiceOrderControllerIntegrationTest}.
 */
@WebMvcTest(controllers = ServiceOrderController.class)
@AutoConfigureMockMvc(addFilters = false)
class ServiceOrderControllerTest {

	private static final String PATH = "/service-orders/average-execution-time";

	@Autowired
	private MockMvc mockMvc;

	@MockitoBean
	private ServiceOrderApplication serviceOrderApplication;

	@MockitoBean
	private DiagnosisApplication diagnosisApplication;

	@MockitoBean
	private ExecutionApplication executionApplication;

	@Test
	void shouldShowTheAverageExecutionTimeOfThePeriodInHours() throws Exception {
		when(executionApplication.calculateAverageExecutionTime(any()))
			.thenReturn(new AverageExecutionTimeResult(Duration.ofMinutes(90), 2));

		mockMvc.perform(get(PATH).param("startDate", "2026-12-01").param("endDate", "2026-12-31"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.averageExecutionTimeInHours").value(1.5))
			.andExpect(jsonPath("$.serviceOrderCount").value(2));

		verifyPeriod(LocalDate.parse("2026-12-01"), LocalDate.parse("2026-12-31"));
	}

	@Test
	void shouldConsiderEveryDateWhenNoneIsInformed() throws Exception {
		when(executionApplication.calculateAverageExecutionTime(any()))
			.thenReturn(new AverageExecutionTimeResult(null, 0));

		mockMvc.perform(get(PATH).param("startDate", ""))
			.andExpect(status().isOk())
			.andExpect(content().json("{\"averageExecutionTimeInHours\": null, \"serviceOrderCount\": 0}"));

		verifyPeriod(null, null);
	}

	@Test
	void shouldRefuseADateInAnInvalidFormat() throws Exception {
		mockMvc.perform(get(PATH).param("startDate", "01/12/2026"))
			.andExpect(status().isBadRequest())
			.andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
			.andExpect(jsonPath("$.detail").value("O valor '01/12/2026' não é válido para 'startDate'."));

		verifyNoInteractions(executionApplication);
	}

	@Test
	void shouldRefuseAPeriodThatStartsAfterItsEnd() throws Exception {
		mockMvc.perform(get(PATH).param("startDate", "2026-12-31").param("endDate", "2026-12-01"))
			.andExpect(status().isUnprocessableContent())
			.andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
			.andExpect(jsonPath("$.detail")
				.value("Período inválido: a data inicial não pode ser depois da data final."));

		verifyNoInteractions(executionApplication);
	}

	private void verifyPeriod(LocalDate startDate, LocalDate endDate) {
		verify(executionApplication)
			.calculateAverageExecutionTime(new CalculateAverageExecutionTimeCommand(new Period(startDate, endDate)));
	}

}
