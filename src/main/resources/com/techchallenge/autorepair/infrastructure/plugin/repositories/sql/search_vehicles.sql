-- Tela de veículos do cliente, com filtros opcionais (nulo = sem filtro): dono e placa exata
SELECT id, customer_id, license_plate, brand, model, model_year, version
FROM vehicle
WHERE (CAST(:customerId AS UUID) IS NULL OR customer_id = CAST(:customerId AS UUID))
  AND (CAST(:licensePlate AS VARCHAR) IS NULL OR license_plate = CAST(:licensePlate AS VARCHAR))
ORDER BY license_plate, id
LIMIT :limit OFFSET :offset
