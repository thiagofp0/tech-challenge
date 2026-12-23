-- OS do veículo atendidas para o cliente, das mais recentes para as mais antigas ("Consulta de Status", ADR-0007)
SELECT id, customer_id, vehicle_id, mechanic_id, status, notes, opened_at, diagnosis_started_at,
       diagnosis_finished_at, execution_started_at, execution_finished_at, finished_at, delivered_at, version
FROM service_order
WHERE customer_id = :customerId
  AND vehicle_id = :vehicleId
ORDER BY opened_at DESC, id DESC
