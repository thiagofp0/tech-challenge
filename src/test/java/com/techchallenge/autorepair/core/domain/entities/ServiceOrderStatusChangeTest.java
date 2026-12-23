package com.techchallenge.autorepair.core.domain.entities;

import static com.techchallenge.autorepair.core.domain.enums.ServiceOrderStatus.AWAITING_APPROVAL;
import static com.techchallenge.autorepair.core.domain.enums.ServiceOrderStatus.FINISHED;
import static com.techchallenge.autorepair.core.domain.enums.ServiceOrderStatus.IN_DIAGNOSIS;
import static com.techchallenge.autorepair.core.domain.enums.ServiceOrderStatus.IN_PROGRESS;
import static com.techchallenge.autorepair.core.domain.enums.ServiceOrderStatus.RECEIVED;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.UUID;

import com.techchallenge.autorepair.core.domain.enums.ServiceOrderStatus;
import com.techchallenge.autorepair.core.domain.exceptions.DomainException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

class ServiceOrderStatusChangeTest {

	private static final UUID ID = UUID.randomUUID();
	private static final UUID EMPLOYEE_ID = UUID.randomUUID();
	private static final Instant CHANGED_AT = Instant.parse("2026-12-19T11:00:00Z");

	@Test
	void shouldRecordFromWhichStatusToWhichWhenAndByWhom() {
		ServiceOrderStatusChange change = new ServiceOrderStatusChange(ID, IN_DIAGNOSIS, AWAITING_APPROVAL, CHANGED_AT,
				EMPLOYEE_ID);

		assertThat(change.getId()).isEqualTo(ID);
		assertThat(change.getFromStatus()).isEqualTo(IN_DIAGNOSIS);
		assertThat(change.getToStatus()).isEqualTo(AWAITING_APPROVAL);
		assertThat(change.getChangedAt()).isEqualTo(CHANGED_AT);
		assertThat(change.getChangedBy()).isEqualTo(EMPLOYEE_ID);
	}

	@Test
	void shouldOpenTheHistoryWithTheReceivedStatusAndNoPreviousOne() {
		ServiceOrderStatusChange opening = ServiceOrderStatusChange.opening(CHANGED_AT, EMPLOYEE_ID);

		assertThat(opening.getId()).isNotNull();
		assertThat(opening.getFromStatus()).isNull();
		assertThat(opening.getToStatus()).isEqualTo(RECEIVED);
		assertThat(opening.getChangedAt()).isEqualTo(CHANGED_AT);
		assertThat(opening.getChangedBy()).isEqualTo(EMPLOYEE_ID);
	}

	@Test
	void shouldAcceptAChangeWithoutAnEmployeeWhenTheCustomerCausedIt() {
		assertThat(new ServiceOrderStatusChange(ID, AWAITING_APPROVAL, FINISHED, CHANGED_AT, null).getChangedBy())
			.isNull();
	}

	@Test
	void shouldBeEqualById() {
		assertThat(new ServiceOrderStatusChange(ID, RECEIVED, IN_DIAGNOSIS, CHANGED_AT, EMPLOYEE_ID))
			.isEqualTo(new ServiceOrderStatusChange(ID, IN_PROGRESS, FINISHED, CHANGED_AT.plusSeconds(1), null))
			.hasSameHashCodeAs(new ServiceOrderStatusChange(ID, null, RECEIVED, CHANGED_AT, EMPLOYEE_ID));
	}

	@Test
	void shouldNotHaveAPreviousStatusOnTheOpening() {
		assertThatThrownBy(() -> new ServiceOrderStatusChange(ID, IN_DIAGNOSIS, RECEIVED, CHANGED_AT, EMPLOYEE_ID))
			.isInstanceOf(DomainException.class)
			.hasMessage("A passagem para Recebida é a abertura da OS e não tem status anterior.");
	}

	@ParameterizedTest
	@EnumSource(value = ServiceOrderStatus.class, names = "RECEIVED", mode = EnumSource.Mode.EXCLUDE)
	void shouldRequireThePreviousStatusAfterTheOpening(ServiceOrderStatus toStatus) {
		assertThatThrownBy(() -> new ServiceOrderStatusChange(ID, null, toStatus, CHANGED_AT, EMPLOYEE_ID))
			.isInstanceOf(DomainException.class)
			.hasMessage("O status anterior da transição é obrigatório depois da abertura da OS.");
	}

	@Test
	void shouldNotGoBackNorStayInTheSameStatus() {
		assertThatThrownBy(() -> new ServiceOrderStatusChange(ID, FINISHED, IN_PROGRESS, CHANGED_AT, EMPLOYEE_ID))
			.isInstanceOf(DomainException.class)
			.hasMessage("A transição de status deve seguir o sentido do fluxo da OS.");
		assertThatThrownBy(() -> new ServiceOrderStatusChange(ID, IN_DIAGNOSIS, IN_DIAGNOSIS, CHANGED_AT, EMPLOYEE_ID))
			.isInstanceOf(DomainException.class)
			.hasMessage("A transição de status deve seguir o sentido do fluxo da OS.");
	}

	@Test
	void shouldNotExistWithoutRequiredData() {
		assertThatThrownBy(() -> new ServiceOrderStatusChange(null, RECEIVED, IN_DIAGNOSIS, CHANGED_AT, EMPLOYEE_ID))
			.isInstanceOf(DomainException.class)
			.hasMessage("O identificador da transição de status é obrigatório.");
		assertThatThrownBy(() -> new ServiceOrderStatusChange(ID, RECEIVED, null, CHANGED_AT, EMPLOYEE_ID))
			.isInstanceOf(DomainException.class)
			.hasMessage("O status novo da transição é obrigatório.");
		assertThatThrownBy(() -> new ServiceOrderStatusChange(ID, RECEIVED, IN_DIAGNOSIS, null, EMPLOYEE_ID))
			.isInstanceOf(DomainException.class)
			.hasMessage("A data da transição de status é obrigatória.");
	}

}
