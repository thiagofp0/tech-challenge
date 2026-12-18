-- Total da tela de veículos do cliente, com os mesmos filtros de search_vehicles.sql
SELECT count(*)
FROM vehicle
WHERE (CAST(:customerId AS UUID) IS NULL OR customer_id = CAST(:customerId AS UUID))
  AND (CAST(:licensePlate AS VARCHAR) IS NULL OR license_plate = CAST(:licensePlate AS VARCHAR))
