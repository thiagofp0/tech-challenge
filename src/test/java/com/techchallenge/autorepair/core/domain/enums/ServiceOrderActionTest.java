package com.techchallenge.autorepair.core.domain.enums;

import static com.techchallenge.autorepair.core.domain.enums.ServiceOrderStatus.AWAITING_APPROVAL;
import static com.techchallenge.autorepair.core.domain.enums.ServiceOrderStatus.FINISHED;
import static com.techchallenge.autorepair.core.domain.enums.ServiceOrderStatus.IN_DIAGNOSIS;
import static com.techchallenge.autorepair.core.domain.enums.ServiceOrderStatus.IN_PROGRESS;
import static com.techchallenge.autorepair.core.domain.enums.ServiceOrderStatus.RECEIVED;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Set;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

class ServiceOrderActionTest {

	/** A máquina de estados da OS (ADR-0006): de quais status cada ação pode partir. */
	private static Set<ServiceOrderStatus> expectedAllowedFrom(ServiceOrderAction action) {
		return switch (action) {
			case ADD_REQUESTED_REPAIR_JOB, ADD_UNREQUESTED_REPAIR_JOB, ADD_INVENTORY_ITEM ->
				Set.of(RECEIVED, IN_DIAGNOSIS);
			case FINISH_DIAGNOSIS -> Set.of(IN_DIAGNOSIS);
			case START_EXECUTION -> Set.of(AWAITING_APPROVAL);
			case FINISH_EXECUTION -> Set.of(IN_PROGRESS);
			case DELIVER_VEHICLE -> Set.of(FINISHED);
		};
	}

	@ParameterizedTest
	@EnumSource(ServiceOrderAction.class)
	void shouldAllowTheActionOnlyFromTheStatusesOfTheStateMachine(ServiceOrderAction action) {
		Set<ServiceOrderStatus> expected = expectedAllowedFrom(action);

		assertThat(action.getAllowedFrom()).containsExactlyInAnyOrderElementsOf(expected);
		for (ServiceOrderStatus status : ServiceOrderStatus.values()) {
			assertThat(action.isAllowedFrom(status)).as("%s a partir de %s", action, status)
				.isEqualTo(expected.contains(status));
		}
	}

	@ParameterizedTest
	@EnumSource(ServiceOrderAction.class)
	void shouldNotAllowAnyActionOnADeliveredOrder(ServiceOrderAction action) {
		assertThat(action.isAllowedFrom(ServiceOrderStatus.DELIVERED)).isFalse();
	}

	@ParameterizedTest
	@EnumSource(ServiceOrderAction.class)
	void shouldDescribeTheActionInPortuguese(ServiceOrderAction action) {
		assertThat(action.getDescription()).isNotBlank().doesNotEndWith(".");
	}

	@ParameterizedTest
	@EnumSource(ServiceOrderAction.class)
	void shouldNotLetTheAllowedStatusesBeChanged(ServiceOrderAction action) {
		assertThatThrownBy(() -> action.getAllowedFrom().add(ServiceOrderStatus.DELIVERED))
			.isInstanceOf(UnsupportedOperationException.class);
	}

}
