-- Simula outra operação gravando a OS: só a versão avança (lock otimista, ADR-0024)
UPDATE service_order
SET version = version + 1
WHERE id = :id
