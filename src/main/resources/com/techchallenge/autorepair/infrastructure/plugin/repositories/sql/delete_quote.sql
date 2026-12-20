-- A OS só tem orçamento a partir do fim do diagnóstico
DELETE FROM quote
WHERE service_order_id = :serviceOrderId
