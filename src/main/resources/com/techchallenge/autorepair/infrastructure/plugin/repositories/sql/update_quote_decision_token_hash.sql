-- Grava o hash SHA-256 do token de decisão do orçamento (ADR-0010, ADR-0026).
-- O token em texto nunca é gravado; um hash anterior é substituído.
UPDATE quote
SET decision_token_hash = :tokenHash
WHERE service_order_id = :serviceOrderId
