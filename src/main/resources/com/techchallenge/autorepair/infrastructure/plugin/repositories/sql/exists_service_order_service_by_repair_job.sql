-- O serviço do catálogo aparece em alguma OS, solicitado ou não pelo cliente
SELECT EXISTS (
    SELECT 1
    FROM service_order_service
    WHERE repair_job_id = :repairJobId
)
