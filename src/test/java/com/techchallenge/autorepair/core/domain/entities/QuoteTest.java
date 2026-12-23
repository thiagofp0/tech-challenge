package com.techchallenge.autorepair.core.domain.entities;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Currency;
import java.util.List;
import java.util.UUID;

import com.techchallenge.autorepair.core.domain.enums.QuoteStatus;
import com.techchallenge.autorepair.core.domain.exceptions.DomainException;
import com.techchallenge.autorepair.core.domain.valueobjects.Money;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

class QuoteTest {

	private static final UUID SERVICE_ORDER_ID = UUID.randomUUID();
	private static final Money SERVICES = Money.of(new BigDecimal("280"));
	private static final Money PARTS = Money.of(new BigDecimal("204.75"));
	private static final Instant GENERATED_AT = Instant.parse("2026-12-19T12:00:00Z");
	private static final Instant DECIDED_AT = Instant.parse("2026-12-19T13:00:00Z");

	@Test
	void shouldBeGeneratedPendingWithTheTotalOfServicesAndParts() {
		Quote quote = new Quote(SERVICE_ORDER_ID, SERVICES, PARTS, QuoteStatus.PENDING, GENERATED_AT, null);

		assertThat(quote.getServiceOrderId()).isEqualTo(SERVICE_ORDER_ID);
		assertThat(quote.getServicesTotal()).isEqualTo(SERVICES);
		assertThat(quote.getPartsTotal()).isEqualTo(PARTS);
		assertThat(quote.getTotalAmount()).isEqualTo(Money.of(new BigDecimal("484.75")));
		assertThat(quote.getStatus()).isEqualTo(QuoteStatus.PENDING);
		assertThat(quote.isDecided()).isFalse();
		assertThat(quote.getGeneratedAt()).isEqualTo(GENERATED_AT);
		assertThat(quote.getDecidedAt()).isNull();
	}

	@Test
	void shouldBeGeneratedFromTheServicesAndPartsOfTheOrderWithTheirFrozenPrices() {
		List<ServiceOrderRepairJob> repairJobs = List.of(
				ServiceOrderTestBuilder.repairJob(true, "Troca de óleo", "120.00", 1),
				ServiceOrderTestBuilder.repairJob(false, "Alinhamento", "80.00", 2));
		List<ServiceOrderInventoryItem> items = List.of(ServiceOrderTestBuilder.reservedItem("Óleo 5W30", "45.50", "4.5"));

		Quote quote = Quote.generate(SERVICE_ORDER_ID, repairJobs, items, GENERATED_AT);

		assertThat(quote.getServiceOrderId()).isEqualTo(SERVICE_ORDER_ID);
		assertThat(quote.getServicesTotal()).isEqualTo(Money.of(new BigDecimal("280")));
		assertThat(quote.getPartsTotal()).isEqualTo(Money.of(new BigDecimal("204.75")));
		assertThat(quote.getTotalAmount()).isEqualTo(Money.of(new BigDecimal("484.75")));
		assertThat(quote.getStatus()).isEqualTo(QuoteStatus.PENDING);
		assertThat(quote.getGeneratedAt()).isEqualTo(GENERATED_AT);
		assertThat(quote.getDecidedAt()).isNull();
	}

	/**
	 * Cada linha é arredondada no próprio total (preço × quantidade, ADR-0015) e o orçamento
	 * soma as linhas já arredondadas: é o valor que o cliente vê em cada linha do e-mail.
	 * Arredondar só a soma daria 10,005, não 10,004.
	 */
	@Test
	void shouldSumTheLinesAfterRoundingEachOne() {
		List<ServiceOrderInventoryItem> items = List.of(ServiceOrderTestBuilder.reservedItem("Aditivo", "10.005", "0.5"),
				ServiceOrderTestBuilder.reservedItem("Graxa", "10.005", "0.5"));

		Quote quote = Quote.generate(SERVICE_ORDER_ID, List.of(), items, GENERATED_AT);

		assertThat(quote.getPartsTotal()).isEqualTo(Money.of(new BigDecimal("10.004")));
		assertThat(quote.getServicesTotal()).isEqualTo(Money.zero(Money.DEFAULT_CURRENCY));
		assertThat(quote.getTotalAmount()).isEqualTo(Money.of(new BigDecimal("10.004")));
	}

	@Test
	void shouldAddRequestedAndUnrequestedServicesAndEveryPartOrSupply() {
		List<ServiceOrderRepairJob> repairJobs = List.of(
				ServiceOrderTestBuilder.repairJob(true, "Troca de óleo", "120.00", 1),
				ServiceOrderTestBuilder.repairJob(true, "Balanceamento", "49.90", 4),
				ServiceOrderTestBuilder.repairJob(false, "Troca das pastilhas", "150.00", 1));
		List<ServiceOrderInventoryItem> items = List.of(ServiceOrderTestBuilder.reservedItem("Óleo 5W30", "45.50", "4.5"),
				ServiceOrderTestBuilder.reservedItem("Filtro de óleo", "30.00", "1"),
				ServiceOrderTestBuilder.reservedItem("Pastilha de freio", "89.99", "4"));

		Quote quote = Quote.generate(SERVICE_ORDER_ID, repairJobs, items, GENERATED_AT);

		// 120 + 49,90 × 4 + 150 = 469,60; 45,50 × 4,5 + 30 + 89,99 × 4 = 594,71
		assertThat(quote.getServicesTotal()).isEqualTo(Money.of(new BigDecimal("469.60")));
		assertThat(quote.getPartsTotal()).isEqualTo(Money.of(new BigDecimal("594.71")));
		assertThat(quote.getTotalAmount()).isEqualTo(Money.of(new BigDecimal("1064.31")));
	}

	@Test
	void shouldBeGeneratedWithZeroForAnOrderWithoutItems() {
		Quote quote = Quote.generate(SERVICE_ORDER_ID, List.of(), List.of(), GENERATED_AT);

		assertThat(quote.getTotalAmount()).isEqualTo(Money.zero(Money.DEFAULT_CURRENCY));
		assertThat(quote.getStatus()).isEqualTo(QuoteStatus.PENDING);
	}

	@Test
	void shouldBeGeneratedWithZeroPartsWhenTheOrderHasOnlyServices() {
		Quote quote = Quote.generate(SERVICE_ORDER_ID,
				List.of(ServiceOrderTestBuilder.repairJob(true, "Troca de óleo", "120.00", 1)), List.of(),
				GENERATED_AT);

		assertThat(quote.getPartsTotal()).isEqualTo(Money.zero(Money.DEFAULT_CURRENCY));
		assertThat(quote.getTotalAmount()).isEqualTo(Money.of(new BigDecimal("120")));
	}

	@Test
	void shouldNotBeGeneratedWithoutTheItemsOfTheOrder() {
		assertThatThrownBy(() -> Quote.generate(SERVICE_ORDER_ID, null, List.of(), GENERATED_AT))
			.isInstanceOf(DomainException.class)
			.hasMessage("O orçamento é gerado a partir dos serviços e das peças/insumos da OS.");
		assertThatThrownBy(() -> Quote.generate(SERVICE_ORDER_ID, List.of(), null, GENERATED_AT))
			.isInstanceOf(DomainException.class)
			.hasMessage("O orçamento é gerado a partir dos serviços e das peças/insumos da OS.");
	}

	@ParameterizedTest
	@EnumSource(value = QuoteStatus.class, names = { "APPROVED", "REJECTED" })
	void shouldRecordTheCustomerDecision(QuoteStatus decision) {
		Quote quote = new Quote(SERVICE_ORDER_ID, SERVICES, PARTS, decision, GENERATED_AT, DECIDED_AT);

		assertThat(quote.isDecided()).isTrue();
		assertThat(quote.getDecidedAt()).isEqualTo(DECIDED_AT);
	}

	@Test
	void shouldBeEqualByTheServiceOrder() {
		assertThat(new Quote(SERVICE_ORDER_ID, SERVICES, PARTS, QuoteStatus.PENDING, GENERATED_AT, null))
			.isEqualTo(new Quote(SERVICE_ORDER_ID, PARTS, SERVICES, QuoteStatus.APPROVED, GENERATED_AT, DECIDED_AT))
			.hasSameHashCodeAs(new Quote(SERVICE_ORDER_ID, PARTS, PARTS, QuoteStatus.PENDING, GENERATED_AT, null));
	}

	@Test
	void shouldNotHaveADecisionDateWhilePending() {
		assertThatThrownBy(() -> new Quote(SERVICE_ORDER_ID, SERVICES, PARTS, QuoteStatus.PENDING, GENERATED_AT,
				DECIDED_AT))
			.isInstanceOf(DomainException.class)
			.hasMessage("Um orçamento pendente não tem data de decisão.");
	}

	@ParameterizedTest
	@EnumSource(value = QuoteStatus.class, names = { "APPROVED", "REJECTED" })
	void shouldNotBeDecidedWithoutTheDecisionDate(QuoteStatus decision) {
		assertThatThrownBy(() -> new Quote(SERVICE_ORDER_ID, SERVICES, PARTS, decision, GENERATED_AT, null))
			.isInstanceOf(DomainException.class)
			.hasMessage("A data da decisão do orçamento é obrigatória.");
	}

	@Test
	void shouldNotBeDecidedBeforeBeingGenerated() {
		assertThatThrownBy(() -> new Quote(SERVICE_ORDER_ID, SERVICES, PARTS, QuoteStatus.APPROVED, GENERATED_AT,
				GENERATED_AT.minusSeconds(1)))
			.isInstanceOf(DomainException.class)
			.hasMessage("A decisão do orçamento não pode ser anterior à sua geração.");
	}

	@Test
	void shouldNotMixCurrencies() {
		Money inDollars = Money.of(BigDecimal.TEN, Currency.getInstance("USD"));

		assertThatThrownBy(() -> new Quote(SERVICE_ORDER_ID, SERVICES, inDollars, QuoteStatus.PENDING, GENERATED_AT,
				null))
			.isInstanceOf(DomainException.class)
			.hasMessageContaining("moedas diferentes");
	}

	@Test
	void shouldNotExistWithoutRequiredData() {
		assertThatThrownBy(() -> new Quote(null, SERVICES, PARTS, QuoteStatus.PENDING, GENERATED_AT, null))
			.isInstanceOf(DomainException.class)
			.hasMessage("A OS do orçamento é obrigatória.");
		assertThatThrownBy(() -> new Quote(SERVICE_ORDER_ID, null, PARTS, QuoteStatus.PENDING, GENERATED_AT, null))
			.isInstanceOf(DomainException.class)
			.hasMessage("O total dos serviços do orçamento é obrigatório.");
		assertThatThrownBy(() -> new Quote(SERVICE_ORDER_ID, SERVICES, null, QuoteStatus.PENDING, GENERATED_AT, null))
			.isInstanceOf(DomainException.class)
			.hasMessage("O total das peças/insumos do orçamento é obrigatório.");
		assertThatThrownBy(() -> new Quote(SERVICE_ORDER_ID, SERVICES, PARTS, null, GENERATED_AT, null))
			.isInstanceOf(DomainException.class)
			.hasMessage("A situação do orçamento é obrigatória.");
		assertThatThrownBy(() -> new Quote(SERVICE_ORDER_ID, SERVICES, PARTS, QuoteStatus.PENDING, null, null))
			.isInstanceOf(DomainException.class)
			.hasMessage("A data de geração do orçamento é obrigatória.");
	}

}
