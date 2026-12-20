-- OS cujo orçamento recebeu este token de decisão (só o hash SHA-256 fica gravado)
SELECT service_order_id
FROM quote
WHERE decision_token_hash = :tokenHash
