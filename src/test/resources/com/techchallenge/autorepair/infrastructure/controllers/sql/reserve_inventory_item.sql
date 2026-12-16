-- Simula uma reserva enquanto o comando "Adiciona peça à OS" não existe (issue #28)
UPDATE inventory_item
SET reserved_quantity = :reservedQuantity,
    version           = version + 1
WHERE id = :id
