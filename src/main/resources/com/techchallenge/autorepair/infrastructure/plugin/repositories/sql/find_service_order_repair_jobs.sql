-- Serviços incluídos na OS (entidade interna ServiceOrderRepairJob)
SELECT id, repair_job_id, service_name, unit_price, quantity, requested_by_customer, added_at
FROM service_order_service
WHERE service_order_id = :serviceOrderId
ORDER BY added_at, id
