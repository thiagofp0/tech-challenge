-- Total gravado do orçamento, que o domínio calcula e não lê de volta
SELECT total_amount
FROM quote
WHERE service_order_id = :serviceOrderId
