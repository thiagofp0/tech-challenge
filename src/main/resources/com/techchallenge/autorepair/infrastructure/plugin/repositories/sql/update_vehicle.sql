-- Lock otimista: só atualiza se a versão ainda é a que foi lida.
-- customer_id muda na transferência do veículo para outro cliente.
UPDATE vehicle
SET customer_id   = :customerId,
    license_plate = :licensePlate,
    brand         = :brand,
    model         = :model,
    model_year    = :modelYear,
    updated_at    = now(),
    version       = version + 1
WHERE id = :id
  AND version = :version
