-- Listagem de OS (issue #36): projeção sem carregar o agregado, com o nome atual do cliente,
-- a placa atual do veículo e o total do orçamento (nulo antes do fim do diagnóstico).
-- :statuses sempre tem ao menos um status (sem filtro = todos); cliente e veículo nulos não filtram.
SELECT so.id, so.status, so.customer_id, c.name AS customer_name, so.vehicle_id, v.license_plate,
       so.mechanic_id, so.opened_at, q.total_amount AS quote_total_amount
FROM service_order so
JOIN customer c ON c.id = so.customer_id
JOIN vehicle v ON v.id = so.vehicle_id
LEFT JOIN quote q ON q.service_order_id = so.id
WHERE so.status IN (:statuses)
  AND (CAST(:customerId AS UUID) IS NULL OR so.customer_id = CAST(:customerId AS UUID))
  AND (CAST(:vehicleId AS UUID) IS NULL OR so.vehicle_id = CAST(:vehicleId AS UUID))
ORDER BY so.opened_at, so.id
LIMIT :limit OFFSET :offset
