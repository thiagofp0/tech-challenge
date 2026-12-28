package com.techchallenge.autorepair.infrastructure.dto.api.responsemodel;

import java.math.BigDecimal;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * O "Tempo Médio de Execução das OS" num período (issue #47). A média é nula quando nenhuma
 * execução terminou no período: não há média, o que é diferente de uma média de zero.
 */
@Schema(description = "Tempo médio de execução das ordens de serviço num período.")
public record AverageExecutionTimeResponseModel(
		@Schema(description = "Média, por OS, do tempo corrido entre o início e o fim da execução, em horas, com 2 "
				+ "casas decimais (1.5 = 1h30); nula se nenhuma execução terminou no período.", example = "1.5",
				nullable = true)
		BigDecimal averageExecutionTimeInHours,
		@Schema(description = "Quantidade de OS que entraram na média.", example = "2") long serviceOrderCount) {
}
