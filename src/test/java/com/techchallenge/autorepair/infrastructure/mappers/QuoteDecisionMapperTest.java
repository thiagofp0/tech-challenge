package com.techchallenge.autorepair.infrastructure.mappers;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.UUID;

import com.techchallenge.autorepair.core.domain.entities.Customer;
import com.techchallenge.autorepair.core.domain.entities.ServiceOrder;
import com.techchallenge.autorepair.core.domain.entities.ServiceOrderTestBuilder;
import com.techchallenge.autorepair.core.domain.entities.Vehicle;
import com.techchallenge.autorepair.core.domain.enums.DocumentType;
import com.techchallenge.autorepair.core.domain.enums.QuoteStatus;
import com.techchallenge.autorepair.core.domain.enums.ServiceOrderStatus;
import com.techchallenge.autorepair.core.domain.exceptions.DomainException;
import com.techchallenge.autorepair.core.domain.results.QuoteReviewResult;
import com.techchallenge.autorepair.core.domain.valueobjects.CustomerDocument;
import com.techchallenge.autorepair.core.domain.valueobjects.Email;
import com.techchallenge.autorepair.core.domain.valueobjects.LicensePlate;
import com.techchallenge.autorepair.core.domain.valueobjects.ModelYear;
import com.techchallenge.autorepair.core.domain.valueobjects.PhoneNumber;
import com.techchallenge.autorepair.infrastructure.dto.api.responsemodel.QuoteReviewResponseModel.Line;
import com.techchallenge.autorepair.infrastructure.dto.api.responsemodel.QuoteReviewResponseModel;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

class QuoteDecisionMapperTest {

	private static final String TOKEN = "Ab1-_Ab1-_Ab1-_Ab1-_Ab1-_Ab1-_Ab1-_Ab1-_Ab1";
	private static final UUID CUSTOMER_ID = UUID.randomUUID();
	private static final UUID VEHICLE_ID = UUID.randomUUID();

	@Test
	void shouldBuildTheCommandsFromTheLinkAndTheForm() {
		assertThat(QuoteDecisionMapper.toReviewCommand(TOKEN).decisionToken()).isEqualTo(TOKEN);
		assertThat(QuoteDecisionMapper.toDecideCommand(TOKEN, "REJECTED").decision()).isEqualTo(QuoteStatus.REJECTED);
	}

	@Test
	void shouldLeaveAnUnknownDecisionForTheCommandToRefuse() {
		assertThatThrownBy(() -> QuoteDecisionMapper.toDecideCommand(TOKEN, "approved"))
			.isInstanceOf(DomainException.class)
			.hasMessage("Informe se o orçamento é aprovado ou reprovado.");
	}

	@ParameterizedTest
	@NullAndEmptySource
	@ValueSource(strings = { "PENDING", "approved", "SIM" })
	void shouldOfferBothDecisionsWhenTheLinkHasNoValidOne(String decision) {
		assertThat(QuoteDecisionMapper.toRequestedDecision(decision)).isNull();
	}

	@Test
	void shouldKeepTheDecisionOfTheLink() {
		assertThat(QuoteDecisionMapper.toRequestedDecision("APPROVED")).isEqualTo(QuoteStatus.APPROVED);
	}

	@Test
	void shouldShowThePendingQuoteInBrazilianFormat() {
		ServiceOrder order = ServiceOrderTestBuilder.inStatus(ServiceOrderStatus.AWAITING_APPROVAL)
			.customerId(CUSTOMER_ID)
			.vehicleId(VEHICLE_ID)
			.build();

		QuoteReviewResponseModel page = QuoteDecisionMapper.toResponse(review(order), QuoteStatus.REJECTED);

		assertThat(page.customerName()).isEqualTo("Maria Silva");
		assertThat(page.vehicle()).isEqualTo("Fiat Argo");
		assertThat(page.licensePlate()).isEqualTo("ABC1D23");
		assertThat(page.serviceOrderId()).isEqualTo(order.getId().toString());
		assertThat(page.requestedRepairJobs())
			.containsExactly(new Line("Troca de óleo", "1", "R$\u00a0120,00", "R$\u00a0120,00"));
		assertThat(page.unrequestedRepairJobs())
			.containsExactly(new Line("Alinhamento", "2", "R$\u00a080,00", "R$\u00a0160,00"));
		assertThat(page.inventoryItems()).containsExactly(new Line("Óleo 5W30", "4,5", "R$\u00a045,50", "R$\u00a0204,75"));
		assertThat(List.of(page.servicesTotal(), page.partsTotal(), page.totalAmount()))
			.containsExactly("R$\u00a0280,00", "R$\u00a0204,75", "R$\u00a0484,75");
		assertThat(page.isPending()).isTrue();
		assertThat(page.isApproved()).isFalse();
		assertThat(page.decidedAt()).isNull();
		assertThat(page.requestedDecision()).isEqualTo(QuoteStatus.REJECTED);
	}

	@Test
	void shouldShowWhenTheQuoteWasDecidedInTheShopTimeZone() {
		ServiceOrder order = ServiceOrderTestBuilder.inStatus(ServiceOrderStatus.AWAITING_APPROVAL)
			.customerId(CUSTOMER_ID)
			.vehicleId(VEHICLE_ID)
			.quoteStatus(QuoteStatus.APPROVED)
			.build();

		QuoteReviewResponseModel page = QuoteDecisionMapper.toResponse(review(order), null);

		assertThat(page.isApproved()).isTrue();
		assertThat(page.isPending()).isFalse();
		assertThat(page.decidedAt())
			.isEqualTo(BrazilianFormat.dateTime(order.getQuote().orElseThrow().getDecidedAt()))
			.matches("\\d{2}/\\d{2}/\\d{4} às \\d{2}:\\d{2}");
	}

	private static QuoteReviewResult review(ServiceOrder order) {
		Customer customer = new Customer(CUSTOMER_ID, "Maria Silva", CustomerDocument.of(DocumentType.CPF, "52998224725"),
				Email.of("maria@exemplo.com"), PhoneNumber.of("11987654321"), 0L);
		Vehicle vehicle = new Vehicle(VEHICLE_ID, CUSTOMER_ID, LicensePlate.of("ABC1D23"), "Fiat", "Argo",
				ModelYear.of(2022), 0L);
		return new QuoteReviewResult(order, customer, vehicle);
	}

}
