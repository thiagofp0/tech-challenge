package com.techchallenge.autorepair.core.domain.results;

import com.techchallenge.autorepair.core.domain.entities.Customer;
import com.techchallenge.autorepair.core.domain.entities.ServiceOrder;
import com.techchallenge.autorepair.core.domain.entities.Vehicle;

/**
 * O que o cliente vê ao abrir o link de decisão do orçamento (ADR-0026): a OS, com o
 * orçamento e os itens, o cliente e o veículo. Se o orçamento já foi decidido, a situação
 * dele está na OS.
 */
public record QuoteReviewResult(ServiceOrder serviceOrder, Customer customer, Vehicle vehicle) {
}
