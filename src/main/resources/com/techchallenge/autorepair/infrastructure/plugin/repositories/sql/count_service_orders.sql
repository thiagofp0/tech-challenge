-- Total da listagem de OS, com os mesmos filtros de search_service_orders.sql
SELECT count(*)
FROM service_order so
WHERE so.status IN (:statuses)
  AND (CAST(:customerId AS UUID) IS NULL OR so.customer_id = CAST(:customerId AS UUID))
  AND (CAST(:vehicleId AS UUID) IS NULL OR so.vehicle_id = CAST(:vehicleId AS UUID))
