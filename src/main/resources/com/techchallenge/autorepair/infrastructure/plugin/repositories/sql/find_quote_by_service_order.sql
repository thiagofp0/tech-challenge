-- Orçamento da OS (entidade interna Quote); total_amount não é lido, o domínio o calcula
SELECT service_order_id, services_total, parts_total, status, generated_at, decided_at
FROM quote
WHERE service_order_id = :serviceOrderId
