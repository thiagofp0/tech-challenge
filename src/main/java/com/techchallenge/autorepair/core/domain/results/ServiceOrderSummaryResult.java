package com.techchallenge.autorepair.core.domain.results;

import java.time.Instant;
import java.util.UUID;

import com.techchallenge.autorepair.core.domain.enums.ServiceOrderStatus;
import com.techchallenge.autorepair.core.domain.valueobjects.LicensePlate;
import com.techchallenge.autorepair.core.domain.valueobjects.Money;

/**
 * Uma linha da "Listagem de OS" (modelo de leitura "Tela de listagem de OS Recebidas",
 * issue #36): o resumo da OS para escolher qual abrir. Do orçamento traz só o total; os
 * itens e o histórico ficam no detalhe. É uma projeção só para leitura, montada pela consulta
 * sem carregar o agregado: o nome do cliente e a placa são os atuais do cliente e do
 * veículo da OS. {@code mechanicId} é nulo enquanto a OS está recebida, e
 * {@code quoteTotalAmount} até o fim do diagnóstico.
 */
public record ServiceOrderSummaryResult(UUID id, ServiceOrderStatus status, UUID customerId, String customerName,
		UUID vehicleId, LicensePlate licensePlate, UUID mechanicId, Instant openedAt, Money quoteTotalAmount) {
}
