-- Lock otimista (ADR-0009): só atualiza se a versão ainda é a que foi lida
UPDATE inventory_item
SET name              = :name,
    description       = :description,
    type              = :type,
    unit_of_measure   = :unitOfMeasure,
    unit_price        = :unitPrice,
    on_hand_quantity  = :onHandQuantity,
    reserved_quantity = :reservedQuantity,
    updated_at        = now(),
    version           = version + 1
WHERE id = :id
  AND version = :version
