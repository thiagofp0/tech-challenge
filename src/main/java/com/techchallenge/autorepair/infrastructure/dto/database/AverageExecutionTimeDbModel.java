package com.techchallenge.autorepair.infrastructure.dto.database;

/**
 * Linha da consulta do tempo médio de execução ({@code calculate_average_execution_time.sql},
 * issue #46): a média em segundos, nula se nenhuma execução terminou no período, e quantas
 * OS entraram nela.
 */
public record AverageExecutionTimeDbModel(Long averageSeconds, long serviceOrderCount) {
}
