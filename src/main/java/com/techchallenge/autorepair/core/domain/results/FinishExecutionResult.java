package com.techchallenge.autorepair.core.domain.results;

import com.techchallenge.autorepair.core.domain.entities.ServiceOrder;

/**
 * Resultado de "Finaliza o serviço no veículo": a OS gravada como finalizada e se o aviso
 * de OS finalizada chegou ao provedor de e-mail (evento "Cliente foi notificado via
 * email"). O envio acontece depois da gravação e pode falhar sem desfazê-la (ADR-0026).
 */
public record FinishExecutionResult(ServiceOrder serviceOrder, boolean customerNotified) {
}
