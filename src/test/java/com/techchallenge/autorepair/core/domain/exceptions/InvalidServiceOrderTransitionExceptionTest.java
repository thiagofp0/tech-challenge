package com.techchallenge.autorepair.core.domain.exceptions;

import static org.assertj.core.api.Assertions.assertThat;

import com.techchallenge.autorepair.core.domain.enums.ServiceOrderAction;
import com.techchallenge.autorepair.core.domain.enums.ServiceOrderStatus;
import org.junit.jupiter.api.Test;

class InvalidServiceOrderTransitionExceptionTest {

	@Test
	void shouldTellTheAttemptedActionTheCurrentStatusAndTheHint() {
		InvalidServiceOrderTransitionException ex = new InvalidServiceOrderTransitionException(
				ServiceOrderStatus.RECEIVED, ServiceOrderAction.FINISH_DIAGNOSIS,
				"O diagnóstico ainda não foi iniciado: adicione um serviço ou uma peça antes.");

		assertThat(ex).isInstanceOf(DomainException.class)
			.hasMessage("Não é possível finalizar o diagnóstico: a OS está com status \"Recebida\". "
					+ "O diagnóstico ainda não foi iniciado: adicione um serviço ou uma peça antes.");
		assertThat(ex.getCurrentStatus()).isEqualTo(ServiceOrderStatus.RECEIVED);
		assertThat(ex.getAttemptedAction()).isEqualTo(ServiceOrderAction.FINISH_DIAGNOSIS);
	}

}
