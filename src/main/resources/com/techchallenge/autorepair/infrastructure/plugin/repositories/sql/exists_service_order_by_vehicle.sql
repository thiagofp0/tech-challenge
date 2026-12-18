-- O veículo aparece em alguma OS, em qualquer status
SELECT EXISTS (
    SELECT 1
    FROM service_order
    WHERE vehicle_id = :vehicleId
)
