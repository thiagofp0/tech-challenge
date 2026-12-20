-- OS recebida mínima, para os testes que só precisam de "existe uma OS".
-- O status vem do enum ServiceOrderStatus como parâmetro.
INSERT INTO service_order (id, customer_id, vehicle_id, status, opened_at, version)
VALUES (:id, :customerId, :vehicleId, :status, now(), 0)
