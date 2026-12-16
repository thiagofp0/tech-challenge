-- Usa o índice único uq_inventory_item_name (V12)
SELECT id
FROM inventory_item
WHERE lower(name) = lower(:name)
