-- Lock otimista (ADR-0009): só exclui se a versão ainda é a que foi lida
DELETE FROM inventory_item
WHERE id = :id
  AND version = :version
