package com.techchallenge.autorepair.infrastructure.dto.database;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

import com.techchallenge.autorepair.core.domain.enums.ServiceOrderStatus;

/**
 * Linha da consulta da listagem de OS ({@code search_service_orders.sql}, issue #36):
 * a OS com o nome do cliente, a placa do veículo e o total do orçamento, nulo antes do
 * fim do diagnóstico.
 */
public record ServiceOrderSummaryDbModel(UUID id, ServiceOrderStatus status, UUID customerId, String customerName,
		UUID vehicleId, String licensePlate, UUID mechanicId, OffsetDateTime openedAt, BigDecimal quoteTotalAmount) {
}
