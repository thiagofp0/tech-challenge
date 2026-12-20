INSERT INTO service_order_service (id, service_order_id, repair_job_id, service_name, unit_price, quantity,
                                   requested_by_customer, added_at)
VALUES (:id, :serviceOrderId, :repairJobId, :serviceName, :unitPrice, :quantity, :requestedByCustomer, :addedAt)
