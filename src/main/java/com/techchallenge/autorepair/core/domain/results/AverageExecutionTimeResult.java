package com.techchallenge.autorepair.core.domain.results;

import java.time.Duration;

/**
 * "Tempo Médio de Execução" (modelo de leitura, issue #46): a média do tempo corrido entre
 * o início e o fim da execução, arredondada para segundos, e quantas OS entraram nela.
 * {@code averageExecutionTime} é nulo quando nenhuma execução terminou no período: não há
 * média, o que é diferente de uma média de zero.
 */
public record AverageExecutionTimeResult(Duration averageExecutionTime, long serviceOrderCount) {
}
