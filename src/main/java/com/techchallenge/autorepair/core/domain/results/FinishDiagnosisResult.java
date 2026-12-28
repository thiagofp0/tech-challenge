package com.techchallenge.autorepair.core.domain.results;

import com.techchallenge.autorepair.core.domain.entities.ServiceOrder;

/**
 * Resultado de "Finaliza o diagnóstico no sistema": a OS gravada, aguardando aprovação com
 * o orçamento, e se o e-mail do orçamento chegou ao provedor (evento "Notificação
 * enviada"). O envio acontece depois da gravação e pode falhar sem desfazê-la (ADR-0026).
 */
public record FinishDiagnosisResult(ServiceOrder serviceOrder, boolean quoteSentToCustomer) {
}
