-- Listagem do catálogo de serviços, com filtros opcionais (nulo = sem filtro).
-- :namePattern já vem com os curingas de LIKE escapados por '\'.
SELECT id, name, description, price, active, version
FROM repair_job
WHERE (CAST(:active AS BOOLEAN) IS NULL OR active = CAST(:active AS BOOLEAN))
  AND (CAST(:namePattern AS VARCHAR) IS NULL OR lower(name) LIKE lower(CAST(:namePattern AS VARCHAR)) ESCAPE '\')
ORDER BY lower(name), id
LIMIT :limit OFFSET :offset
