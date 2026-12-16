-- Total da listagem de peças cadastradas, com os mesmos filtros de search_inventory_items.sql
SELECT count(*)
FROM inventory_item
WHERE (CAST(:type AS VARCHAR) IS NULL OR type = CAST(:type AS VARCHAR))
  AND (CAST(:namePattern AS VARCHAR) IS NULL OR lower(name) LIKE lower(CAST(:namePattern AS VARCHAR)) ESCAPE '\')
