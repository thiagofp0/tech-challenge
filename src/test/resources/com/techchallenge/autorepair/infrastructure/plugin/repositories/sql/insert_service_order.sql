-- O enum ServiceOrderStatus ainda não existe (issue #24): o status vem como parâmetro
INSERT INTO service_order (id, customer_id, vehicle_id, status, opened_at, version)
VALUES (:id, :customerId, :vehicleId, :status, now(), 0)
