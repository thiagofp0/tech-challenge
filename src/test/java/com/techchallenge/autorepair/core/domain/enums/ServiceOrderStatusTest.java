package com.techchallenge.autorepair.core.domain.enums;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.techchallenge.autorepair.core.domain.exceptions.DomainException;
import org.junit.jupiter.api.Test;

class ServiceOrderStatusTest {

	@Test
	void shouldFollowTheOrderOfTheFlow() {
		assertThat(ServiceOrderStatus.RECEIVED.isAtOrAfter(ServiceOrderStatus.RECEIVED)).isTrue();
		assertThat(ServiceOrderStatus.IN_DIAGNOSIS.isAtOrAfter(ServiceOrderStatus.RECEIVED)).isTrue();
		assertThat(ServiceOrderStatus.FINISHED.isAtOrAfter(ServiceOrderStatus.IN_PROGRESS)).isTrue();
		assertThat(ServiceOrderStatus.DELIVERED.isAtOrAfter(ServiceOrderStatus.FINISHED)).isTrue();
		assertThat(ServiceOrderStatus.RECEIVED.isAtOrAfter(ServiceOrderStatus.IN_DIAGNOSIS)).isFalse();
		assertThat(ServiceOrderStatus.AWAITING_APPROVAL.isAtOrAfter(ServiceOrderStatus.IN_PROGRESS)).isFalse();
	}

	@Test
	void shouldDescribeEachStatusWithItsNameInTheUbiquitousLanguage() {
		assertThat(ServiceOrderStatus.values()).extracting(ServiceOrderStatus::getDescription)
			.containsExactly("Recebida", "Em diagnóstico", "Aguardando aprovação", "Em execução", "Finalizada",
					"Entregue");
	}

	@Test
	void shouldFindTheStatusByItsName() {
		assertThat(ServiceOrderStatus.fromName("RECEIVED")).isEqualTo(ServiceOrderStatus.RECEIVED);
		assertThat(ServiceOrderStatus.fromName("AWAITING_APPROVAL")).isEqualTo(ServiceOrderStatus.AWAITING_APPROVAL);
	}

	@Test
	void shouldRefuseAnUnknownStatusName() {
		assertThatThrownBy(() -> ServiceOrderStatus.fromName("received")).isInstanceOf(DomainException.class)
			.hasMessage("Status da OS desconhecido: received.");
		assertThatThrownBy(() -> ServiceOrderStatus.fromName("CANCELLED")).isInstanceOf(DomainException.class)
			.hasMessage("Status da OS desconhecido: CANCELLED.");
	}

}
