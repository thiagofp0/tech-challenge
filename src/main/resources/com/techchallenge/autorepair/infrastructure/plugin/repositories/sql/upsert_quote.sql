-- Grava o orçamento da OS. Atualiza em vez de regravar para preservar o que o domínio
-- ainda não carrega (o hash do token de decisão, ADR-0010).
INSERT INTO quote (service_order_id, services_total, parts_total, total_amount, status, generated_at, decided_at)
VALUES (:serviceOrderId, :servicesTotal, :partsTotal, :totalAmount, :status, :generatedAt, :decidedAt)
ON CONFLICT (service_order_id) DO UPDATE
SET services_total = EXCLUDED.services_total,
    parts_total    = EXCLUDED.parts_total,
    total_amount   = EXCLUDED.total_amount,
    status         = EXCLUDED.status,
    generated_at   = EXCLUDED.generated_at,
    decided_at     = EXCLUDED.decided_at
