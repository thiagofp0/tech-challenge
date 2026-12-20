-- Hash do token de decisão gravado no orçamento, que o domínio não carrega
SELECT decision_token_hash
FROM quote
WHERE service_order_id = :serviceOrderId
