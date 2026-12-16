-- Listagem de peças cadastradas, com filtros opcionais (nulo = sem filtro).
-- :namePattern já vem com os curingas de LIKE escapados por '\'.
SELECT id, name, description, type, unit_of_measure, unit_price, on_hand_quantity, reserved_quantity, version
FROM inventory_item
WHERE (CAST(:type AS VARCHAR) IS NULL OR type = CAST(:type AS VARCHAR))
  AND (CAST(:namePattern AS VARCHAR) IS NULL OR lower(name) LIKE lower(CAST(:namePattern AS VARCHAR)) ESCAPE '\')
ORDER BY lower(name), id
LIMIT :limit OFFSET :offset
