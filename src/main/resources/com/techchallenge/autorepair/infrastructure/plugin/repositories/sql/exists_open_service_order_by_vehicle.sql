-- O veículo tem alguma OS em aberto, isto é, ainda não entregue
SELECT EXISTS (
    SELECT 1
    FROM service_order
    WHERE vehicle_id = :vehicleId
      AND status <> :deliveredStatus
)
